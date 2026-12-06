# Slime Rancher Wiki 參考資料包（給 mcslime 使用）

整理時間：2026-12-05 02:21　來源：https://slimerancher.fandom.com/

## 先看這裡

1. `index.md`：所有條目清單與連結。
2. 想查某種史萊姆：`Slimes/<名稱>_slime[_sr1|_sr2]/info.md`。SR2 模組請優先看 `_sr2`，或沒有後綴的（只在單一代登場）。
3. 同一種類的 Plort／Gordo／Largo 圖文彙整在 `Plorts/<名稱>_plort/`、`Gordos/<名稱>_gordo/`、`Largos/<名稱>_largo/`。
4. `Largos/largo_source_table.md`：哪些史萊姆能融合，附飲食、最愛與價值。
5. `Other/textures_sr2/`：wiki 收集的 SR2 2D 貼圖。

## 資料夾結構

```
slime_rancher_wiki/
├─ README.md
├─ index.md
└─ <分類>/
   └─ <條目>/
      ├─ info.md      原文重點、infobox、來源網址、圖片對照表
      └─ <條目>_<用途>.png / .webp
```

### 檔名規則

| 檔名片段 | 意思 |
|---|---|
| `_front` | infobox 主圖／圖鑑圖 |
| `_radiant`、`_arcane` 等 | infobox 的其他造型（Radiant、Secret Style） |
| `_face_*` | 表情圖（alarmed、happy、hungry…） |
| `_plort`／`_gordo` | 該史萊姆的 Plort／Gordo 圖 |
| `_diet_*`、`_favorite_*`、`_favorite_toy_*` | 飲食類別、最愛食物、最愛玩具圖示 |
| `_location_*` | 區域圖示 |
| 其他 | 依圖片說明或 wiki 原檔名命名 |

### 圖片格式

- 尺寸為 wiki 原圖尺寸，不是縮圖。
- Fandom 的圖片伺服器會把原檔重新壓成 WebP 再送出，指定原格式的請求被拒絕（HTTP 403），因此**像素內容可能與原始上傳檔有輕微壓縮差異**。
- 有透明背景或無損的靜態圖已轉成 PNG（轉檔本身無損）；不透明的截圖與動畫保留 `.webp`。對照表標「動畫」的是動態圖。

## 統計

「頁數」含併入的子頁（Gallery、Locations 等）；「彙整」是我從其他頁擷取組成的資料夾，wiki 上沒有對應的獨立頁。同一張圖會放進多個相關條目，所以圖檔數大於不重複圖片數。

| 分類 | 中文 | 條目資料夾 | 其中彙整 | wiki 頁數 | 圖檔數 |
|---|---|---|---|---|---|
| Slimes | 史萊姆 | 54 | 0 | 84 | 1023 |
| Largos | Largo 融合史萊姆 | 24 | 23 | 1 | 43 |
| Gordos | Gordo 巨型史萊姆 | 32 | 24 | 10 | 459 |
| Plorts | Plort | 36 | 29 | 7 | 161 |
| Food | 食物（肉／果／菜／特殊） | 61 | 0 | 62 | 701 |
| Toys | 史萊姆玩具 | 2 | 0 | 2 | 38 |
| Resources | Slime Science 資源 | 40 | 0 | 40 | 197 |
| Locations | 區域、地點、寶藏艙 | 65 | 0 | 92 | 713 |
| Ranch_Buildings | 牧場設施與地塊建築 | 18 | 0 | 20 | 157 |
| Gadgets | 道具裝置（採集、傳送、工具） | 136 | 0 | 140 | 964 |
| Decorations | 裝飾與 Curios | 292 | 0 | 293 | 1559 |
| Vacpack_and_Upgrades | Vacpack 與升級 | 16 | 0 | 17 | 94 |
| Cosmetics | 時裝、Chroma、Secret Style | 16 | 0 | 16 | 156 |
| Characters | 角色與人物 | 17 | 0 | 23 | 60 |
| Mechanics | 遊戲機制、行為、模式 | 49 | 0 | 57 | 462 |
| Other | 其他 | 19 | 0 | 21 | 255 |
| **合計** | | **877** | 76 | **885** | **7042** |

不重複圖片：1931／6057 張下載成功。總大小約 1.60 GB。

## 失敗與缺漏

### 沒下載到的圖片（4126 張）

- `0.3.5AntiGravZone.gif`（尚未下載）→ Mechanics/unused_features
- `0.3.5LabPrototype.png`（尚未下載）→ Locations/the_lab
- `0.3.5LabPrototypeWithoutPassage.png`（尚未下載）→ Locations/the_lab
- `0.3.6LabWith0.3.5Assets.png`（尚未下載）→ Locations/the_lab
- `10main.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `11gordo.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `1245786297134485566.webp`（尚未下載）→ Toys/slime_toys_sr2
- `1245786310975684668.webp`（尚未下載）→ Toys/slime_toys_sr2
- `1245786317758140576.webp`（尚未下載）→ Toys/slime_toys_sr2
- `12cliffs.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `13main.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `14cliffs.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `15path.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `1702C5D1-FD45-4E77-A482-7FE9A5540DA7.webp`（尚未下載）→ Slimes/radiant_slimes
- `1grotto.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `20160414193534_1.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `20160414193543_1.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `20160417114539_1.jpg`（尚未下載）→ Ranch_Buildings/range_exchange, Locations/the_ranch
- `20170720101442_1.jpg`（尚未下載）→ Resources/echoes
- `20251009105827_1.jpg`（尚未下載）→ Mechanics/plort_doors
- `2tunnel.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `3279DDB9-43B9-4036-B647-ABF5DA3242E5.jpeg`（尚未下載）→ Other/slime_rancher_2
- `3enter.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `4main.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `5DRComplete.png`（尚未下載）→ Mechanics/five_day_rush
- `5DRExtractor.gif`（尚未下載）→ Mechanics/five_day_rush
- `5DRPlortMarket.png`（尚未下載）→ Mechanics/five_day_rush
- `5DRStartingoff.png`（尚未下載）→ Mechanics/five_day_rush
- `5tunnel.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `6gordo.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `7DB27446-7DE7-49F4-BF51-26B6A1674025.jpeg`（尚未下載）→ Other/slime_rancher_2
- `7ZeePre051Mail.png`（尚未下載）→ Ranch_Buildings/starmail
- `7ZeeProtoMail.png`（尚未下載）→ Ranch_Buildings/starmail
- `7tunnel.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `8platform.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `9spring.jpg`（尚未下載）→ Locations/the_indigo_quarry
- `?.png`（尚未下載）→ Other/faqs
- `??.png`（尚未下載）→ Locations/far_far_range
- `???.png`（尚未下載）→ Characters/npcs
- `????.png`（尚未下載）→ Locations/world_map
- `ARBoomPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARCourtyardGateWaitingToOpen.gif`（尚未下載）→ Locations/the_ancient_ruins
- `ARHoneyPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARInsideRuinsViewTeaser.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARPhosphorPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARPinkPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARRadPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARRockPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARTP1.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP10.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP10Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP11.gif`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP11Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP12.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP12Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP13.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP13Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP14.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP14Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP1Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP2.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP2Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP3.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP3Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP4.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP4Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP5.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP5Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP6.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP6Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP7.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP7Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP8.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP8Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP9.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTP9Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins
- `ARTTP1.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins_transition
- `ARTTP1Map.png`（尚未下載）→ Locations/treasure_pods_the_ancient_ruins_transition
- `ARTabbyPlortStatue.png`（尚未下載）→ Locations/the_ancient_ruins
- `ARWarpTempleUnfinished.png`（尚未下載）→ Locations/the_ancient_ruins
- `A_Beach_Maybe.webp`（尚未下載）→ Other/slime_rancher_2
- `Accelerator_Location.png`（尚未下載）→ Locations/treasure_pods_ember_valley
- `ActiveSlimeStage.gif`（尚未下載）→ Decorations/slime_stage_sr1
- `ActiveSlimeballHoop.gif`（尚未下載）→ Decorations/slimeball_hoop
- `Afterdark.png`（尚未下載）→ Mechanics/pronto_mart
- `AgitatedYolkySlime.png`（尚未下載）→ Slimes/yolky_slime
- `AirDrive.png`（尚未下載）→ Vacpack_and_Upgrades/vacpack_sr1
- `AncientRuinsBloktober1.jpg`（尚未下載）→ Locations/the_ancient_ruins
- `AncientRuinsBloktober2.jpg`（尚未下載）→ Locations/the_ancient_ruins
- `AncientRuinsBoomStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsGoldGordo1.png`（尚未下載）→ Mechanics/rush_mode
- `AncientRuinsGoldGordo1Map.png`（尚未下載）→ Mechanics/rush_mode
- `AncientRuinsHoneyStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsPhosphorStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsPinkStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsQuantumStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsRadStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsRockStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsTabbyStatue.png`（尚未下載）→ Mechanics/slime_statue
- `AncientRuinsTeleporterActivating.gif`（尚未下載）→ Locations/the_ancient_ruins, Locations/the_glass_desert
- `Angry_old_puddle_slime.webp`（尚未下載）→ Slimes/puddle_slime_sr1
- `Animated.gif`（尚未下載）→ Resources/royal_jelly_sr1
- `Another_View_2.png`（尚未下載）→ Locations/the_ancient_ruins
- `Another_View_Night.png`（尚未下載）→ Locations/the_ancient_ruins
- `Another_Viw.png`（尚未下載）→ Locations/the_ancient_ruins
- `Another_photo_of_the_Archway.png`（尚未下載）→ Locations/the_archway
- `Apiary1despawn.gif`（尚未下載）→ Gadgets/novice_apiary
- `Apiary1extracting.gif`（尚未下載）→ Gadgets/novice_apiary
- `Apiary1ready.gif`（尚未下載）→ Gadgets/novice_apiary
- `Apiary3despawn.gif`（尚未下載）→ Gadgets/master_apiary
- `Apiary3extracting.gif`（尚未下載）→ Gadgets/master_apiary
- `Apiary3ready.gif`（尚未下載）→ Gadgets/master_apiary
- `Apiary4despawn.gif`（尚未下載）→ Gadgets/royal_apiary
- `Apiary4extracting.gif`（尚未下載）→ Gadgets/royal_apiary
- `Apiary4ready.gif`（尚未下載）→ Gadgets/royal_apiary
- `Aquatic_Area.png`（尚未下載）→ Locations/the_grey_labyrinth, Locations/the_grey_labyrinth_waterworks
- `AshIsleST.png`（尚未下載）→ Mechanics/static_teleporters
- `AshIsleVaultClosed.png`（尚未下載）→ Locations/the_vaults_ash_isle
- `AshIsleVaultEntrance.png`（尚未下載）→ Locations/the_vaults_ash_isle
- `Ash_Isle.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_Isle_2.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_Isle_3.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_Isle_4.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_Isle_5.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_Isle_Map.png`（尚未下載）→ Locations/the_indigo_quarry
- `Ash_isle_location.png`（尚未下載）→ Locations/the_indigo_quarry
- `AugmentedVacpackHold.gif`（尚未下載）→ Vacpack_and_Upgrades/vacpack_sr1
- `AugmentedVacpackRejectItem.gif`（尚未下載）→ Vacpack_and_Upgrades/vacpack_sr1
- `AugmentedVacpackShoot.gif`（尚未下載）→ Vacpack_and_Upgrades/vacpack_sr1
- `BObChickenIcon.png`（尚未下載）→ Characters/viktor_humphries
- `BeaIntroPic.png`（尚未下載）→ Vacpack_and_Upgrades/vacpack_sr2
- `BeachBallRender.png`（尚未下載）→ Toys/slime_toys_sr2
- `BeachBallrender.png`（尚未下載）→ Toys/slime_toys
- `Beach_ball.png`（尚未下載）→ Slimes/pink_slime_sr1, Toys/slime_toys, Slimes/slimes, Mechanics/vr_playground
- `Beach_ball_location.png`（尚未下載）→ Toys/slime_toys
- `Beach_ball_map.png`（尚未下載）→ Toys/slime_toys
- `BeatrixIconLowQuality.png`（尚未下載）→ Decorations/music_pillar, Decorations/music_tile
- `Beatrix_LeBeau.jpg`（尚未下載）→ Other/slime_rancher
- `Beatrix_LeBeau_Concept.jpg`（尚未下載）→ Other/concept_art, Other/slime_rancher
- `BeeperBotrender.png`（尚未下載）→ Toys/slime_toys
- `Beeper_Bot.png`（尚未下載）→ Other/downloadable_content, Toys/slime_toys
- `BigRockRenderSR2.png`（尚未下載）→ Toys/slime_toys_sr2
- `BigRockrender.png`（尚未下載）→ Toys/slime_toys
- `BigSlimeGateARCourtyard.png`（尚未下載）→ Mechanics/slime_gate
- `Big_Rock.png`（尚未下載）→ Slimes/rock_slime_sr1, Toys/slime_toys, Slimes/slimes
- `Big_Rock_SR2.png`（尚未下載）→ Slimes/rock_slime_sr2, Toys/slime_toys_sr2, Slimes/slimes_sr2
- `Big_Rock_location.png`（尚未下載）→ Toys/slime_toys
- `Big_Rock_map.png`（尚未下載）→ Toys/slime_toys
- `Blue_Echo.png`（尚未下載）→ Resources/echoes
- `Blue_Sanctuary_Portal.png`（尚未下載）→ Gadgets/warp_tech
- `Blue_Slime_Icon.png`（尚未下載）→ Mechanics/unused_features
- `BombBallRender.png`（尚未下載）→ Toys/slime_toys_sr2
- `BombBallrender.gif`（尚未下載）→ Toys/slime_toys
- `Boom_slime's_appearing_in_04..png`（尚未下載）→ Locations/the_indigo_quarry
- `BopGoblinrender.png`（尚未下載）→ Toys/slime_toys
- `Bop_Goblin.png`（尚未下載）→ Other/downloadable_content, Toys/slime_toys
- `Both_kinds_of_tabby_flutter_radiant_-phoenixbee-feralferret.png`（尚未下載）→ Slimes/radiant_slimes, Largos/flutter_largo
- `Brine_Spout_Drained.png`（尚未下載）→ Resources/deep_brine_sr2
- `Broken_Caretaker_map_icon.png`（尚未下載）→ Decorations/half_circle_grass_platform, Decorations/round_grass_platform, Decorations/step_grass_platfrom
- `Brown_Catto.png`（尚未下載）→ Mechanics/pronto_mart
- `BuildSite.gif`（尚未下載）→ Mechanics/rush_mode, Gadgets/slime_science
- `ButtonDocile.png`（尚未下載）→ Slimes/slimes, Slimes/slimes_sr2, Slimes/the_tarr, Characters/viktor_humphries
- `ButtonNYI.png`（尚未下載）→ Slimes/slimes
- `BuyTheDemoPlz.png`（尚未下載）→ Mechanics/game_modes
- `BuzzyBeeRenderSR2.png`（尚未下載）→ Toys/slime_toys_sr2
- `BuzzyBeerender.png`（尚未下載）→ Toys/slime_toys
- `CA575389-69BE-4B36-9C45-E5556C7A40FC.jpeg`（尚未下載）→ Other/slime_rancher_2
- `Capture2.PNG`（尚未下載）→ Locations/the_ancient_ruins
- `Carousel_Location.png`（尚未下載）→ Locations/treasure_pods_ember_valley
- `Cave_area.png`（尚未下載）→ Locations/the_grey_labyrinth, Locations/the_grey_labyrinth_lava_depths
- `Cave_entrance_powderfall_bluffs.png`（尚未下載）→ Locations/powderfall_bluffs
- `CellSlimulationMoss_Coast_1.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationMoss_Coast_2.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationMoss_Entrance.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationMoss_FlowerField.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationMoss_HoneyPerch.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationMoss_NorthPass.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_Bridgeway.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_DonutHole.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_FeralColumns.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_MirrorIsland.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_Onsen.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationQuarry_OverUnder.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_BigTree.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_CoralArch.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_GordoIsland.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_Hill.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_Hub.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_Intro.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_Roundabout.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_Shortcut.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulationReef_TunnelQuarry.png`（尚未下載）→ Locations/the_slimeulation
- `CellSlimulation_DigiBridge2.png`（尚未下載）→ Locations/the_slimeulation
- `CellVIKTOR_ViktorLab.png`（尚未下載）→ Locations/viktors_workshop
- `CharcoalBrickRenderSR2.png`（尚未下載）→ Toys/slime_toys_sr2
- `CharcoalBrickrender.gif`（尚未下載）→ Toys/slime_toys
- `Cinder_Grove_2.png`（尚未下載）→ Locations/the_indigo_quarry
- `Cinder_Grove_3.png`（尚未下載）→ Locations/the_indigo_quarry
- `Cinder_Grove_4.png`（尚未下載）→ Locations/the_indigo_quarry
- `Cinder_Grove_5.png`（尚未下載）→ Locations/the_indigo_quarry
- …另有 3926 張

### 頁面本身沒有圖片（45 頁）

- Plorts: Twin Plort
- Locations: Rainbow Island
- Locations: Treasure Pods/Grey Labyrinth
- Locations: Treasure Pods/Nimble Valley
- Locations: Treasure Pods/The Sanctuary
- Ranch_Buildings: Corral (Slime Rancher 2)
- Ranch_Buildings: Incinerator (Slime Rancher 2)
- Ranch_Buildings: Pond (Slime Rancher 2)
- Ranch_Buildings: Pond (Slime Rancher)
- Ranch_Buildings: Silo (Slime Rancher 2)
- Ranch_Buildings: Silo (Slime Rancher)
- Gadgets: Hydro SHower
- Gadgets: Portable Fabricator
- Gadgets: Prismatic Teleporters
- Characters: Caretaker
- Characters: Mochi Miles
- Characters: Rayvians
- Characters: Thora West
- Mechanics: Controls
- Mechanics: Exchange Station
- Mechanics: Fear
- Mechanics: Game Modes
- Mechanics: Ghostly Drone
- Mechanics: Harmonizer
- Mechanics: Harmonizers
- Mechanics: Knocked Out
- Mechanics: Loading Screen Texts
- Mechanics: Newbucks
- Mechanics: Rainbow Coins
- Mechanics: Sanctuary Themes
- Mechanics: Shock
- Mechanics: Sleep
- Mechanics: Slime Gate
- Mechanics: Slime Statue
- Mechanics: Stabilizing Gate
- Mechanics: Stacking
- Mechanics: Static Teleporters
- Mechanics: Water Springs
- Other: Ancient Technology of The Far, Far Range
- Other: FAQs
- Other: Slime Rancher 2: Original Soundtrack
- Other: Slime Rancher: Original Soundtrack
- Other: Slime Rancher: Original Soundtrack II + The Casey Sessions
- Other: Textures (Slime Rancher 2)
- Other: Upcoming Features

### 原 wiki 標示未完成或施工中的頁面（97 頁，內容可能不全）

Agitation, Angler Slime, Angry Statue, Batty Slime, Briar Chickadoo (Slime Rancher 2), Briar Hen (Slime Rancher 2), Caretaker, Carrot (Slime Rancher 2), Chickadoo (Slime Rancher 2), Chicken Breeding, Cotton Slime, Crystal Slime (Slime Rancher 2), Cuberry (Slime Rancher 2), Dervish Slime (Slime Rancher 2), Feral Slimes (Slime Rancher 2), Fire Slime (Slime Rancher 2), Floating Ruin Block, Flutter Slime, Glitch Slime, Glitch Slime/Gallery, Gold Slime (Slime Rancher 2), Gold Slime (Slime Rancher), Golden Archway, Golden Crystal Statue, Golden Honey Statue, Golden Phosphor Statue, Golden Pink Statue, Golden Rock Statue, Gordo Slimes, Gordo Slimes/Locations, Green Pine Tree, Green Pine Tree Duo, Heart Beet (Slime Rancher), Hen Hen (Slime Rancher 2), Honey Slime (Slime Rancher 2), Hunger, Hunter Slime (Slime Rancher 2), Hunter Slime (Slime Rancher), Hyper Slime, Labyrinth Archway, Labyrinth Half Archway, Largo Slimes, Lucky Slime (Slime Rancher 2), Lucky Slime (Slime Rancher), Mike Thomas, Mint Mango (Slime Rancher 2), Monomi Park, Nullifier, Oasis/Locations, Painted Chickadoo (Slime Rancher 2), Painted Hen (Slime Rancher 2), Pink Flower Bulb, Pink Glow Flowers, Pogofruit (Slime Rancher 2), Portable Fabricator, Pounce, Prickle Pear (Slime Rancher 2), Puddle Slime (Slime Rancher 2), Radiant Crystal Cluster, Radiant Slimes, Rainbow Island, Rock Slime (Slime Rancher 2), Saber Slime (Slime Rancher), Sand Pile, Sea Hen, Shadow Slime, Shock, Shocked Statue, Silo (Slime Rancher 2), Simple Stone Pillar, Slime Rancher 2, Slime Rancher 2: Original Soundtrack, Slime Science (Slime Rancher 2), Slime Science/Gadgets, Sloomber Slime, Small Purple Mushroom, Snow Pile, Sprinkles, Stone Potted Plant, Stony Chickadoo (Slime Rancher 2), Stony Hen (Slime Rancher 2), Tall Palm Tree, Tangle Slime (Slime Rancher 2), The Grey Labyrinth/Dream Land, The Grey Labyrinth/Impossible Sky, The Grey Labyrinth/Lava Depths, The Grey Labyrinth/The Terrarium, The Grey Labyrinth/Waterworks, The Sanctuary, The Slimeulation, The Slimeulation/Gallery, Treasure Pods/Ember Valley, Treasure Pods/Grey Labyrinth, Treasure Pods/Starlight Strand, Trellis Archway, Twin Slime, VR Playground

### 刻意沒收錄

- 版本更新紀錄（Game Versions 系列）、消歧義頁、重新導向頁、使用者部落格與討論。
- wiki 站務或惡搞頁：Community Guidelines、How to Help、Featured Page、Custom、Mike.js、Meowware、Slime Rancher Wiki、What if mochi was... diferent.。
- 影片與音樂檔、導覽列小圖示。

## 授權

- 文字：Slime Rancher Wiki 貢獻者，CC BY-SA 3.0。轉用需註明來源並以相同方式分享。
- 圖像：遊戲美術版權屬 Monomi Park。本資料夾供參考；若模組要公開發布，建議重繪，不要直接使用原圖。
