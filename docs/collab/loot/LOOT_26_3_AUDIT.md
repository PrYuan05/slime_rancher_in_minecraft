# 掉落表 26.3 格式稽核（2026-12-18）

`data/mcslime/loot_table` 共 202 張，舊格式 143 張，全部是手寫 JSON（`src/main/resources`）。datagen 產生的 9 張（`src/generated`）本來就是新格式。
會寫出舊格式的產生腳本只有 `docs/art_spec_v7/labyrinth_zone_plants/paint_zone_plants.py`（labyrinth_ruby_grass、labyrinth_ember_fungus），一起改了。

轉換工具：`python -I docs/collab/loot/convert_loot_26_3.py [--check]`。檢查測試：`LootTableFormatTest`（單元）、`loot_tables_26_3`（GameTest）。

## 各類的檔案清單

### 只有「撐過爆炸」條件（掉自己）（125）

`advanced_gordo_snare`, `auto_feeder`, `chiseled_monolith_ice`, `chiseled_monolith_ice_stairs`, `cracked_ground_ice`, `crimson_spruce_leaves`, `crimson_spruce_log`, `cuberry_log`, `cuberry_sapling`, `ember_ash_rock`, `ember_boulder_rock`, `ember_boulder_rock_dark`, `ember_boulder_rock_dark_violet`, `ember_boulder_rock_violet`, `ember_clay_orange`, `ember_clay_red`, `ember_clay_yellow`, `ember_red_shrub`, `ev_amber_glow`, `ev_amber_log`, `ev_amber_tuft`, `ev_cave_lava_seam`, `ev_cave_lava_seam_cross`, `ev_cave_lava_seam_vertical`, `ev_cave_plate_rock`, `ev_cave_plate_rock_violet`, `ev_charwood_log`, `ev_magma_crack`, `ev_ochre_poppy`, `ev_palm_leaves`, `ev_palm_log`, `ev_sun_daisy`, `ev_teal_bell`, `garden_dome`, `garden_rail`, `glacier_deep_ice`, `glacier_ice_core`, `glacier_icicle`, `glacier_icicle_tip`, `glacier_snow_cap`, `glacier_snow_cap_stairs`, `harvester`, `home_portal`, `incinerator`, `kookadoba_log`, `kookadoba_sapling`, `labyrinth_capsule_lamp`, `labyrinth_ember_fungus`, `labyrinth_lava_plant`, `labyrinth_ruby_grass`, `labyrinth_shelf_fungus`, `labyrinth_swirl_medallion`, `labyrinth_windmill_hub`, `magma_palm_frond_tip`, `magma_palm_leaves`, `magma_palm_log`, `master_gordo_snare`, `mint_mango_log`, `mint_mango_sapling`, `novice_gordo_snare`, `nutrient_soil`, `pb_cave_ice_floor`, `pb_cave_ice_rock`, `pb_frost_flower`, `pb_frost_shrub`, `pb_spire_leaves`, `phase_lemon_log`, `phase_lemon_sapling`, `plort_collector`, `plort_intake`, `plort_market_board`, `plort_price_sign`, `pogofruit_log`, `pogofruit_sapling`, `polaricherry_log`, `polaricherry_sapling`, `pomegranite_log`, `pomegranite_sapling`, `prickle_pear_log`, `prickle_pear_sapling`, `refinery`, `refinery_base`, `refinery_casing`, `rf_bonsai_leaves`, `rf_bonsai_log`, `rf_coral_rock`, `rf_coral_rock_light`, `rf_cypress_leaves`, `rf_cypress_log`, `rf_glow_vine`, `ruby_grass_block`, `scarecrow`, `sea_fog_lamp`, `silo`, `slime_music_box`, `sprinkler`, `sr2_cave_floor`, `sr2_cave_roof`, `sr2_cave_wall`, `sr2_glacier_ice`, `sr2_snow`, `ss_blue_rock`, `ss_blue_sand`, `ss_blue_tuft`, `ss_cave_rock`, `ss_cyan_rock`, `ss_dune_tuft`, `ss_golden_sand`, `ss_magenta_rock`, `ss_mangrove_wood`, `ss_pink_rock`, `ss_pink_sand`, `ss_pink_tuft`, `ss_puffball_log`, `ss_ruin_carving`, `ss_ruin_seam`, `ss_ruin_stone`, `ss_ruin_stone_pale`, `ss_ruin_stone_rose`, `ss_sandstone`, `ss_sandstone_amber`, `ss_sandstone_rose`, `ss_spiral_shroom`, `ss_star_glow`, `ss_white_rock`

### 果樹葉（8）

`cuberry_leaves`, `kookadoba_leaves`, `mint_mango_leaves`, `phase_lemon_leaves`, `pogofruit_leaves`, `polaricherry_leaves`, `pomegranite_leaves`, `prickle_pear_leaves`

### 作物（4）

`heart_beet_crop`, `oca_oca_crop`, `odd_onion_crop`, `silver_parsnip_crop`

### 半磚（2）

`chiseled_monolith_ice_slab`, `glacier_snow_cap_slab`

### 灰燼層（1）

`ash_layer`

### 要絲綢之觸（1）

`aurora_crack`

### 要剪刀（1）

`ember_teal_tuft`

### 要剪刀或絲綢之觸（1）

`labyrinth_hanging_kelp`
