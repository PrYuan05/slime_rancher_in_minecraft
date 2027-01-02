package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.FruitTreeLogBlock;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import com.pryuan.mcslime.block.HangingFruitBlock;
import com.pryuan.mcslime.block.NutrientSoilBlock;
import com.pryuan.mcslime.block.PlortIntakeBlock;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
import com.pryuan.mcslime.block.RefineryBlock;
import com.pryuan.mcslime.block.RefineryPartBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.TreasurePodBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(McSlimeMod.MODID);

    // Economy & Multiblock Refinery (3x3x3) + Standalone Plort Market
    public static final DeferredBlock<RefineryBlock> REFINERY =
            BLOCKS.registerBlock("refinery", RefineryBlock::new);
    public static final DeferredBlock<RefineryPartBlock> REFINERY_CASING =
            BLOCKS.registerBlock("refinery_casing", RefineryPartBlock::new);
    public static final DeferredBlock<RefineryPartBlock> REFINERY_BASE =
            BLOCKS.registerBlock("refinery_base", RefineryPartBlock::new);
    public static final DeferredBlock<PlortMarketBoardBlock> PLORT_MARKET_BOARD =
            BLOCKS.registerBlock("plort_market_board", PlortMarketBoardBlock::new);
    public static final DeferredBlock<PlortPriceSignBlock> PLORT_PRICE_SIGN =
            BLOCKS.registerBlock("plort_price_sign", PlortPriceSignBlock::new);
    public static final DeferredBlock<PlortIntakeBlock> PLORT_INTAKE =
            BLOCKS.registerBlock("plort_intake", PlortIntakeBlock::new);

    // Create-style Dynamic Zoning Ranch Devices
    public static final DeferredBlock<DynamicZoneBlock> SPRINKLER =
            BLOCKS.registerBlock("sprinkler", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.SPRINKLER, p));
    public static final DeferredBlock<NutrientSoilBlock> NUTRIENT_SOIL =
            BLOCKS.registerBlock("nutrient_soil", NutrientSoilBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.GardenRailBlock> GARDEN_RAIL =
            BLOCKS.registerBlock("garden_rail", com.pryuan.mcslime.block.GardenRailBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.GardenDomeBlock> GARDEN_DOME =
            BLOCKS.registerBlock("garden_dome", com.pryuan.mcslime.block.GardenDomeBlock::new);
    // (air_net_projector and solar_shield blocks removed: both are corral upgrades in the ranch menu now)
    public static final DeferredBlock<DynamicZoneBlock> PLORT_COLLECTOR =
            BLOCKS.registerBlock("plort_collector", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR, p));
    public static final DeferredBlock<DynamicZoneBlock> SCARECROW =
            BLOCKS.registerBlock("scarecrow", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.SCARECROW, p));
    public static final DeferredBlock<DynamicZoneBlock> HARVESTER =
            BLOCKS.registerBlock("harvester", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.HARVESTER, p));
    public static final DeferredBlock<DynamicZoneBlock> AUTO_FEEDER =
            BLOCKS.registerBlock("auto_feeder", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER, p));
    public static final DeferredBlock<DynamicZoneBlock> SLIME_MUSIC_BOX =
            BLOCKS.registerBlock("slime_music_box", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX, p));

    // Exploration
    public static final DeferredBlock<TreasurePodBlock> TREASURE_POD =
            BLOCKS.registerBlock("treasure_pod", TreasurePodBlock::new);

    public static final DeferredBlock<com.pryuan.mcslime.block.GiantEggBlock> GIANT_EGG =
            BLOCKS.registerBlock("giant_egg", com.pryuan.mcslime.block.GiantEggBlock::new);

    /** Crystal 史萊姆長在地上的晶簇（水槍可擊碎）。 */
    public static final DeferredBlock<com.pryuan.mcslime.block.IncineratorBlock> INCINERATOR =
            BLOCKS.registerBlock("incinerator", com.pryuan.mcslime.block.IncineratorBlock::new);
    /** Ash on the ground: a snow-like layer, 1 to 16 high, with a feathered edge. */
    public static final DeferredBlock<com.pryuan.mcslime.block.AshLayerBlock> ASH_LAYER =
            BLOCKS.registerBlock("ash_layer", p -> new com.pryuan.mcslime.block.AshLayerBlock(p.strength(0.1F)
                    .sound(net.minecraft.world.level.block.SoundType.SAND).replaceable().forceSolidOff()
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.SiloBlock> SILO =
            BLOCKS.registerBlock("silo", com.pryuan.mcslime.block.SiloBlock::new);
    /** Every cell of a full-size silo besides its middle column; there is no item for it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.SiloPartBlock> SILO_PART =
            BLOCKS.registerBlock("silo_part", com.pryuan.mcslime.block.SiloPartBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.GordoSnareBlock> NOVICE_GORDO_SNARE =
            BLOCKS.registerBlock("novice_gordo_snare", p -> new com.pryuan.mcslime.block.GordoSnareBlock(p, 0));
    public static final DeferredBlock<com.pryuan.mcslime.block.GordoSnareBlock> ADVANCED_GORDO_SNARE =
            BLOCKS.registerBlock("advanced_gordo_snare", p -> new com.pryuan.mcslime.block.GordoSnareBlock(p, 1));
    public static final DeferredBlock<com.pryuan.mcslime.block.GordoSnareBlock> MASTER_GORDO_SNARE =
            BLOCKS.registerBlock("master_gordo_snare", p -> new com.pryuan.mcslime.block.GordoSnareBlock(p, 2));
    public static final DeferredBlock<com.pryuan.mcslime.block.CrystalSpikeBlock> CRYSTAL_SPIKE =
            BLOCKS.registerBlock("crystal_spike", com.pryuan.mcslime.block.CrystalSpikeBlock::new);

    // SR2 Science Gadgets (M2)
    public static final DeferredBlock<com.pryuan.mcslime.block.SlimeBaitBlock> SLIME_BAIT =
            BLOCKS.registerBlock("slime_bait", com.pryuan.mcslime.block.SlimeBaitBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.HydroTurretBlock> HYDRO_TURRET =
            BLOCKS.registerBlock("hydro_turret", com.pryuan.mcslime.block.HydroTurretBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.TeleporterBlock> TELEPORTER =
            BLOCKS.registerBlock("teleporter", com.pryuan.mcslime.block.TeleporterBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.MarketLinkBlock> MARKET_LINK =
            BLOCKS.registerBlock("market_link", com.pryuan.mcslime.block.MarketLinkBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.RefineryLinkBlock> REFINERY_LINK =
            BLOCKS.registerBlock("refinery_link", com.pryuan.mcslime.block.RefineryLinkBlock::new);

    // SR2 Harvestable Resource Nodes (M3)
    public static final DeferredBlock<com.pryuan.mcslime.block.ResourceNodeBlock> RESOURCE_NODE_MINERAL =
            BLOCKS.registerBlock("resource_node_mineral", p -> new com.pryuan.mcslime.block.ResourceNodeBlock(com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind.MINERAL, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.ResourceNodeBlock> RESOURCE_NODE_GEYSER =
            BLOCKS.registerBlock("resource_node_geyser", p -> new com.pryuan.mcslime.block.ResourceNodeBlock(com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind.GEYSER, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.ResourceNodeBlock> RESOURCE_NODE_HIVE =
            BLOCKS.registerBlock("resource_node_hive", p -> new com.pryuan.mcslime.block.ResourceNodeBlock(com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind.HIVE, p));
    /** 陽光樹液：貼在樹幹側面（SR2 resourceNodeOreSunSap）。 */
    public static final DeferredBlock<com.pryuan.mcslime.block.SunSapNodeBlock> RESOURCE_NODE_SUN_SAP =
            BLOCKS.registerBlock("resource_node_sun_sap", p -> new com.pryuan.mcslime.block.SunSapNodeBlock(
                    p.sound(net.minecraft.world.level.block.SoundType.HONEY_BLOCK)));

    // Hanging Fruit Blocks (legacy compatibility)
    public static final DeferredBlock<HangingFruitBlock> HANGING_POGOFRUIT =
            BLOCKS.registerBlock("hanging_pogofruit", p -> new HangingFruitBlock(McSlimeItems.POGOFRUIT, p));
    public static final DeferredBlock<HangingFruitBlock> HANGING_MINT_MANGO =
            BLOCKS.registerBlock("hanging_mint_mango", p -> new HangingFruitBlock(McSlimeItems.MINT_MANGO, p));

    // 7 SR2/SR1 Slender Fruit Tree Logs (6px wide matching paint_foods.py)
    public static final DeferredBlock<FruitTreeLogBlock> POGOFRUIT_LOG =
            BLOCKS.registerBlock("pogofruit_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> MINT_MANGO_LOG =
            BLOCKS.registerBlock("mint_mango_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> CUBERRY_LOG =
            BLOCKS.registerBlock("cuberry_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> PHASE_LEMON_LOG =
            BLOCKS.registerBlock("phase_lemon_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> POLARICHERRY_LOG =
            BLOCKS.registerBlock("polaricherry_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> POMEGRANITE_LOG =
            BLOCKS.registerBlock("pomegranite_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> PRICKLE_PEAR_LOG =
            BLOCKS.registerBlock("prickle_pear_log", FruitTreeLogBlock::new);
    public static final DeferredBlock<FruitTreeLogBlock> KOOKADOBA_LOG =
            BLOCKS.registerBlock("kookadoba_log", FruitTreeLogBlock::new);

    // 7 SR2/SR1 Fruiting Leaves (age 0..3 -> right-click to harvest ripe fruit!)
    public static final DeferredBlock<FruitingLeavesBlock> POGOFRUIT_LEAVES =
            BLOCKS.registerBlock("pogofruit_leaves", p -> new FruitingLeavesBlock(McSlimeItems.POGOFRUIT, p));
    public static final DeferredBlock<FruitingLeavesBlock> MINT_MANGO_LEAVES =
            BLOCKS.registerBlock("mint_mango_leaves", p -> new FruitingLeavesBlock(McSlimeItems.MINT_MANGO, p));
    public static final DeferredBlock<FruitingLeavesBlock> CUBERRY_LEAVES =
            BLOCKS.registerBlock("cuberry_leaves", p -> new FruitingLeavesBlock(McSlimeItems.CUBERRY, p));
    public static final DeferredBlock<FruitingLeavesBlock> PHASE_LEMON_LEAVES =
            BLOCKS.registerBlock("phase_lemon_leaves", p -> new FruitingLeavesBlock(McSlimeItems.PHASE_LEMON, p));
    public static final DeferredBlock<FruitingLeavesBlock> POLARICHERRY_LEAVES =
            BLOCKS.registerBlock("polaricherry_leaves", p -> new FruitingLeavesBlock(McSlimeItems.POLARICHERRY, p));
    public static final DeferredBlock<FruitingLeavesBlock> POMEGRANITE_LEAVES =
            BLOCKS.registerBlock("pomegranite_leaves", p -> new FruitingLeavesBlock(McSlimeItems.POMEGRANITE, p));
    public static final DeferredBlock<FruitingLeavesBlock> PRICKLE_PEAR_LEAVES =
            BLOCKS.registerBlock("prickle_pear_leaves", p -> new FruitingLeavesBlock(McSlimeItems.PRICKLE_PEAR, p));
    public static final DeferredBlock<FruitingLeavesBlock> KOOKADOBA_LEAVES =
            BLOCKS.registerBlock("kookadoba_leaves", p -> new FruitingLeavesBlock(() -> McSlimeItems.KOOKADOBA.get(), true, p));

    // 7 SR2/SR1 Fruit Tree Saplings (compact 4-5 block tall per-species canopies)
    public static final DeferredBlock<FruitTreeSaplingBlock> POGOFRUIT_SAPLING =
            BLOCKS.registerBlock("pogofruit_sapling",
                    p -> new FruitTreeSaplingBlock(POGOFRUIT_LOG::get, POGOFRUIT_LEAVES::get, FruitTreeSaplingBlock.TreeShape.POGOFRUIT, HANGING_POGOFRUIT, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> MINT_MANGO_SAPLING =
            BLOCKS.registerBlock("mint_mango_sapling",
                    p -> new FruitTreeSaplingBlock(MINT_MANGO_LOG::get, MINT_MANGO_LEAVES::get, FruitTreeSaplingBlock.TreeShape.MINT_MANGO, HANGING_MINT_MANGO, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> CUBERRY_SAPLING =
            BLOCKS.registerBlock("cuberry_sapling",
                    p -> new FruitTreeSaplingBlock(CUBERRY_LOG::get, CUBERRY_LEAVES::get, FruitTreeSaplingBlock.TreeShape.CUBERRY, null, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> PHASE_LEMON_SAPLING =
            BLOCKS.registerBlock("phase_lemon_sapling",
                    p -> new FruitTreeSaplingBlock(PHASE_LEMON_LOG::get, PHASE_LEMON_LEAVES::get, FruitTreeSaplingBlock.TreeShape.PHASE_LEMON, null, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> POLARICHERRY_SAPLING =
            BLOCKS.registerBlock("polaricherry_sapling",
                    p -> new FruitTreeSaplingBlock(POLARICHERRY_LOG::get, POLARICHERRY_LEAVES::get, FruitTreeSaplingBlock.TreeShape.POLARICHERRY, null, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> POMEGRANITE_SAPLING =
            BLOCKS.registerBlock("pomegranite_sapling",
                    p -> new FruitTreeSaplingBlock(POMEGRANITE_LOG::get, POMEGRANITE_LEAVES::get, FruitTreeSaplingBlock.TreeShape.POMEGRANITE, null, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> PRICKLE_PEAR_SAPLING =
            BLOCKS.registerBlock("prickle_pear_sapling",
                    p -> new FruitTreeSaplingBlock(PRICKLE_PEAR_LOG::get, PRICKLE_PEAR_LEAVES::get, FruitTreeSaplingBlock.TreeShape.PRICKLE_PEAR, null, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> KOOKADOBA_SAPLING =
            BLOCKS.registerBlock("kookadoba_sapling",
                    p -> new FruitTreeSaplingBlock(KOOKADOBA_LOG::get, KOOKADOBA_LEAVES::get, FruitTreeSaplingBlock.TreeShape.KOOKADOBA, null, p));

    // 8 SR1/SR2 Multi-Harvest Veggie Crops
    public static final DeferredBlock<SlimeCropBlock> SLIME_CARROT_CROP =
            BLOCKS.registerBlock("slime_carrot_crop", p -> new SlimeCropBlock(() -> McSlimeItems.SLIME_CARROT.get(), p));
    public static final DeferredBlock<SlimeCropBlock> WATER_LETTUCE_CROP =
            BLOCKS.registerBlock("water_lettuce_crop", p -> new SlimeCropBlock(() -> McSlimeItems.WATER_LETTUCE.get(), p));
    public static final DeferredBlock<SlimeCropBlock> HEART_BEET_CROP =
            BLOCKS.registerBlock("heart_beet_crop", p -> new SlimeCropBlock(() -> McSlimeItems.HEART_BEET.get(), p));
    public static final DeferredBlock<SlimeCropBlock> OCA_OCA_CROP =
            BLOCKS.registerBlock("oca_oca_crop", p -> new SlimeCropBlock(() -> McSlimeItems.OCA_OCA.get(), p));
    public static final DeferredBlock<SlimeCropBlock> ODD_ONION_CROP =
            BLOCKS.registerBlock("odd_onion_crop", p -> new SlimeCropBlock(() -> McSlimeItems.ODD_ONION.get(), p));
    public static final DeferredBlock<SlimeCropBlock> SILVER_PARSNIP_CROP =
            BLOCKS.registerBlock("silver_parsnip_crop", p -> new SlimeCropBlock(() -> McSlimeItems.SILVER_PARSNIP.get(), p));
    public static final DeferredBlock<SlimeCropBlock> GILDED_GINGER_CROP =
            BLOCKS.registerBlock("gilded_ginger_crop", p -> new SlimeCropBlock(() -> McSlimeItems.GILDED_GINGER.get(), p));
    public static final DeferredBlock<SlimeCropBlock> TURBO_TATER_CROP =
            BLOCKS.registerBlock("turbo_tater_crop", p -> new SlimeCropBlock(() -> McSlimeItems.TURBO_TATER.get(), p));

    // SR2 Rainbow Island Custom Terrain & Foliage Blocks
    public static final DeferredBlock<Block> STARLIGHT_PINK_GRASS = BLOCKS.registerSimpleBlock("starlight_pink_grass",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> STARLIGHT_BLUE_GRASS = BLOCKS.registerSimpleBlock("starlight_blue_grass",
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> STARLIGHT_PINK_LEAVES = BLOCKS.registerBlock("starlight_pink_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_PINK).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion()));
    public static final DeferredBlock<Block> STARLIGHT_BLUE_LEAVES = BLOCKS.registerBlock("starlight_blue_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion()));
    public static final DeferredBlock<Block> EMBER_GRASS = BLOCKS.registerSimpleBlock("ember_grass",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.6F).sound(SoundType.GRASS));
    /** Ember Valley's northern waterfall country: teal grass (#2AA198) on ember soil. */
    public static final DeferredBlock<Block> EMBER_TEAL_GRASS = BLOCKS.registerSimpleBlock("ember_teal_grass",
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> EMBER_CYPRESS_LEAVES = BLOCKS.registerBlock("ember_cypress_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(0.2F).sound(SoundType.GRASS).noOcclusion()));
    public static final DeferredBlock<Block> FROZEN_STONE = BLOCKS.registerSimpleBlock("frozen_stone",
            p -> p.mapColor(MapColor.ICE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> ICY_GLACIER_STONE = BLOCKS.registerSimpleBlock("icy_glacier_stone",
            p -> p.mapColor(MapColor.ICE).strength(1.2F, 4.0F).sound(SoundType.GLASS).friction(0.88F));
    public static final DeferredBlock<Block> FROZEN_STONE_BRICKS = BLOCKS.registerSimpleBlock("frozen_stone_bricks",
            p -> p.mapColor(MapColor.ICE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());

    public static final DeferredBlock<com.pryuan.mcslime.block.SlimeSeaFluid.SlimeSeaLiquidBlock> SLIME_SEA =
            BLOCKS.registerBlock("slime_sea", com.pryuan.mcslime.block.SlimeSeaFluid.SlimeSeaLiquidBlock::new);

    // Rainbow Fields 2D-tinted grass blocks & foliage
    public static final DeferredBlock<com.pryuan.mcslime.block.RainbowGrassBlock> RAINBOW_GRASS_BLOCK =
            BLOCKS.registerBlock("rainbow_grass_block",
                    p -> new com.pryuan.mcslime.block.RainbowGrassBlock(
                            p.mapColor(MapColor.GRASS).randomTicks().strength(0.6F).sound(SoundType.GRASS)));
    public static final DeferredBlock<com.pryuan.mcslime.block.RainbowShortGrassBlock> RAINBOW_SHORT_GRASS =
            BLOCKS.registerBlock("rainbow_short_grass",
                    p -> new com.pryuan.mcslime.block.RainbowShortGrassBlock(
                            p.mapColor(MapColor.PLANT).replaceable().noCollision().instabreak()
                                    .sound(SoundType.GRASS)
                                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XYZ)
                                    .ignitedByLava()
                                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<com.pryuan.mcslime.block.RainbowTallGrassBlock> RAINBOW_TALL_GRASS =
            BLOCKS.registerBlock("rainbow_tall_grass",
                    p -> new com.pryuan.mcslime.block.RainbowTallGrassBlock(
                            p.mapColor(MapColor.PLANT).replaceable().noCollision().instabreak()
                                    .sound(SoundType.GRASS)
                                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                                    .ignitedByLava()
                                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));

    // M2 Story Exploration & Puzzle Blocks (Unmineable)
    public static final DeferredBlock<com.pryuan.mcslime.block.StoryPortalBlock> STORY_PORTAL =
            BLOCKS.registerBlock("story_portal", com.pryuan.mcslime.block.StoryPortalBlock::new);
    /** A return portal cell while it rises out of its Gordo's dais (about a second, then a story_portal again). */
    public static final DeferredBlock<com.pryuan.mcslime.block.StoryPortalRisingBlock> STORY_PORTAL_RISING =
            BLOCKS.registerBlock("story_portal_rising", com.pryuan.mcslime.block.StoryPortalRisingBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.PlortStatueBlock> PLORT_STATUE =
            BLOCKS.registerBlock("plort_statue", com.pryuan.mcslime.block.PlortStatueBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.PlortDoorBlock> PLORT_DOOR =
            BLOCKS.registerBlock("plort_door", com.pryuan.mcslime.block.PlortDoorBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.PlortDoorPartBlock> PLORT_DOOR_PART =
            BLOCKS.registerBlock("plort_door_part", com.pryuan.mcslime.block.PlortDoorPartBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.GeyserBlock> GEYSER =
            BLOCKS.registerBlock("geyser", com.pryuan.mcslime.block.GeyserBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.AuroraBridgeBlock> AURORA_BRIDGE =
            BLOCKS.registerBlock("aurora_bridge", com.pryuan.mcslime.block.AuroraBridgeBlock::new);
    // --- route A terrain (terrain session): Rainbow Fields surface blocks, Gordo geyser, spawn plateau guide beacon
    public static final DeferredBlock<Block> SR2_SOIL = BLOCKS.registerSimpleBlock("sr2_soil",
            p -> p.mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> SR2_SOFT_ROCK_LIGHT = BLOCKS.registerSimpleBlock("sr2_soft_rock_light",
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_SOFT_ROCK = BLOCKS.registerSimpleBlock("sr2_soft_rock",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_SOFT_ROCK_DARK = BLOCKS.registerSimpleBlock("sr2_soft_rock_dark",
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    // Lava Depths (Grey Labyrinth) warm cave rock: the same soft rock painted salmon / dusty rose (L1 #93 round 12)
    public static final DeferredBlock<Block> SR2_SOFT_ROCK_EMBER = BLOCKS.registerSimpleBlock("sr2_soft_rock_ember",
            p -> p.mapColor(MapColor.TERRACOTTA_PINK).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_SOFT_ROCK_EMBER_LIGHT = BLOCKS.registerSimpleBlock("sr2_soft_rock_ember_light",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    /** SR2 soft rock's stairs and slab (2026-12-21: the Sky's slope edges; stand-in texture, the soft rock's own). */
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> SR2_SOFT_ROCK_STAIRS =
            BLOCKS.registerBlock("sr2_soft_rock_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    SR2_SOFT_ROCK.get().defaultBlockState(),
                    p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> SR2_SOFT_ROCK_SLAB =
            BLOCKS.registerBlock("sr2_soft_rock_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> SR2_SANDSTONE = BLOCKS.registerSimpleBlock("sr2_sandstone",
            p -> p.mapColor(MapColor.SAND).strength(0.8F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_SAND = BLOCKS.registerSimpleBlock("sr2_sand",
            p -> p.mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<com.pryuan.mcslime.block.GordoGeyserBlock> GORDO_GEYSER =
            BLOCKS.registerBlock("gordo_geyser", com.pryuan.mcslime.block.GordoGeyserBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.GuideBeaconBlock> GUIDE_BEACON =
            BLOCKS.registerBlock("guide_beacon", com.pryuan.mcslime.block.GuideBeaconBlock::new);

    // --- route A M2 (terrain session): Ember Valley and Powderfall surface blocks, sea fog lamp, home portal pair
    public static final DeferredBlock<Block> EMBER_CLAY_ORANGE = BLOCKS.registerSimpleBlock("ember_clay_orange",
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.25F, 4.2F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_CLAY_RED = BLOCKS.registerSimpleBlock("ember_clay_red",
            p -> p.mapColor(MapColor.TERRACOTTA_RED).strength(1.25F, 4.2F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_CLAY_YELLOW = BLOCKS.registerSimpleBlock("ember_clay_yellow",
            p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.25F, 4.2F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_BOULDER_ROCK = BLOCKS.registerSimpleBlock("ember_boulder_rock",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_BOULDER_ROCK_DARK = BLOCKS.registerSimpleBlock("ember_boulder_rock_dark",
            p -> p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_ASH_ROCK = BLOCKS.registerSimpleBlock("ember_ash_rock",
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.5F, 6.0F).sound(SoundType.TUFF).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_RED_SHRUB = BLOCKS.registerBlock("ember_red_shrub",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_RED).strength(0.2F).sound(SoundType.AZALEA_LEAVES)));
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberTealTuftBlock> EMBER_TEAL_TUFT = BLOCKS.registerBlock("ember_teal_tuft",
            p -> new com.pryuan.mcslime.block.EmberTealTuftBlock(p.mapColor(MapColor.COLOR_CYAN).replaceable().noCollision().instabreak()
                    .sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<com.pryuan.mcslime.block.MoondewFlowerBlock> MOONDEW_FLOWER = BLOCKS.registerBlock("moondew_flower",
            p -> new com.pryuan.mcslime.block.MoondewFlowerBlock(p.mapColor(MapColor.COLOR_LIGHT_BLUE).noCollision().instabreak()
                    .sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<Block> RUBY_GRASS_BLOCK = BLOCKS.registerSimpleBlock("ruby_grass_block",
            p -> p.mapColor(MapColor.COLOR_RED).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> SR2_SNOW = BLOCKS.registerSimpleBlock("sr2_snow",
            p -> p.mapColor(MapColor.SNOW).strength(0.2F).sound(SoundType.SNOW));
    public static final DeferredBlock<Block> SR2_GLACIER_ICE = BLOCKS.registerSimpleBlock("sr2_glacier_ice",
            p -> p.mapColor(MapColor.ICE).strength(0.5F).sound(SoundType.GLASS).friction(0.98F));
    public static final DeferredBlock<com.pryuan.mcslime.block.SeaFogLampBlock> SEA_FOG_LAMP =
            BLOCKS.registerBlock("sea_fog_lamp", com.pryuan.mcslime.block.SeaFogLampBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.HomePortalBlock> HOME_PORTAL =
            BLOCKS.registerBlock("home_portal", com.pryuan.mcslime.block.HomePortalBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.MapDataNodeBlock> MAP_DATA_NODE =
            BLOCKS.registerBlock("map_data_node", com.pryuan.mcslime.block.MapDataNodeBlock::new);
    /** 開關台：SR2 去程傳送門的啟動開關（材質 session 2026-12-11；邏輯與擺放由地形的 portal_flow 接上）。 */
    public static final DeferredBlock<com.pryuan.mcslime.block.PortalSwitchBlock> PORTAL_SWITCH =
            BLOCKS.registerBlock("portal_switch", com.pryuan.mcslime.block.PortalSwitchBlock::new);
    /** 一比一開關台的上半顆球：看不見，只給碰撞與點擊（審查者 session 2026-12-11）。 */
    public static final DeferredBlock<com.pryuan.mcslime.block.PortalSwitchTopBlock> PORTAL_SWITCH_TOP =
            BLOCKS.registerBlock("portal_switch_top", com.pryuan.mcslime.block.PortalSwitchTopBlock::new);

    // M2 Non-Tinted Signature SR2 Flora & Trees
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> REDWOOD_LOG =
            BLOCKS.registerBlock("redwood_log",
                    p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                            p.mapColor(MapColor.TERRACOTTA_RED).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<Block> REDWOOD_LEAVES =
            BLOCKS.registerSimpleBlock("redwood_leaves",
                    p -> p.mapColor(MapColor.COLOR_CYAN).strength(0.2F).sound(SoundType.GRASS).noOcclusion());
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> AURORA_PINE_LOG =
            BLOCKS.registerBlock("aurora_pine_log",
                    p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                            p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.0F).sound(SoundType.WOOD).lightLevel(s -> 4)));
    public static final DeferredBlock<Block> AURORA_PINE_LEAVES =
            BLOCKS.registerBlock("aurora_pine_leaves",
                    p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_CYAN).strength(0.2F).sound(SoundType.AMETHYST).noOcclusion().lightLevel(s -> 9)));
    public static final DeferredBlock<Block> AURORA_FLOWER =
            BLOCKS.registerSimpleBlock("aurora_flower",
                    p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 9));
    public static final DeferredBlock<Block> STARLIGHT_GLOW_SHROOM_BLUE =
            BLOCKS.registerSimpleBlock("starlight_glow_shroom_blue",
                    p -> p.mapColor(MapColor.COLOR_BLUE).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 10));
    public static final DeferredBlock<Block> STARLIGHT_GLOW_SHROOM_PINK =
            BLOCKS.registerSimpleBlock("starlight_glow_shroom_pink",
                    p -> p.mapColor(MapColor.COLOR_PINK).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 10));
    public static final DeferredBlock<Block> STAR_BLOOM_FLOWER =
            BLOCKS.registerSimpleBlock("star_bloom_flower",
                    p -> p.mapColor(MapColor.COLOR_MAGENTA).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 6));
    public static final DeferredBlock<Block> EMBER_SPIKE_FLOWER =
            BLOCKS.registerSimpleBlock("ember_spike_flower",
                    p -> p.mapColor(MapColor.COLOR_ORANGE).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 5));
    /** SR2's round lily pad, flat on the water like the vanilla one (it used to be a full cube). */
    public static final DeferredBlock<Block> GIANT_LILYPAD =
            BLOCKS.<Block>registerBlock("giant_lilypad", net.minecraft.world.level.block.LilyPadBlock::new,
                    p -> p.mapColor(MapColor.PLANT).instabreak().sound(SoundType.LILY_PAD).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    /** One quarter of the 2×2 big lily pad (worldgen only; drops a giant lily pad). */
    public static final DeferredBlock<com.pryuan.mcslime.block.GiantLilypadBigBlock> GIANT_LILYPAD_BIG =
            BLOCKS.registerBlock("giant_lilypad_big", com.pryuan.mcslime.block.GiantLilypadBigBlock::new,
                    p -> p.mapColor(MapColor.PLANT).instabreak().sound(SoundType.LILY_PAD).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));

    // M3 Grey Labyrinth Gray-to-Gilded Stone Bricks & Void Crack (Unmineable)
    public static final DeferredBlock<Block> LABYRINTH_DARK_BRICK =
            BLOCKS.registerSimpleBlock("labyrinth_dark_brick",
                    p -> p.mapColor(MapColor.DEEPSLATE).strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS));
    public static final DeferredBlock<Block> LABYRINTH_STONE_BRICK =
            BLOCKS.registerSimpleBlock("labyrinth_stone_brick",
                    p -> p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<Block> LABYRINTH_PALE_BRICK =
            BLOCKS.registerSimpleBlock("labyrinth_pale_brick",
                    p -> p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> GILDED_LABYRINTH_BRICK =
            BLOCKS.registerSimpleBlock("gilded_labyrinth_brick",
                    p -> p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.GILDED_BLACKSTONE).lightLevel(s -> 7));
    public static final DeferredBlock<com.pryuan.mcslime.block.ShadowPotBlock> SHADOW_POT =
            BLOCKS.registerBlock("shadow_pot", com.pryuan.mcslime.block.ShadowPotBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthVoidCrackBlock> LABYRINTH_VOID_CRACK =
            BLOCKS.registerBlock("labyrinth_void_crack", com.pryuan.mcslime.block.LabyrinthVoidCrackBlock::new);
    /** Labyrinth shelf fungus (SR2 entry routes; RPOdy1XP2WI 7:40:06): flat blue-violet caps on short cream stems with
     *  cyan specks at their foot, hung on a wall face as a cluster of three shelves. A faint glow. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWallMountBlock> LABYRINTH_SHELF_FUNGUS = BLOCKS.registerBlock("labyrinth_shelf_fungus",
            p -> new com.pryuan.mcslime.block.LabyrinthWallMountBlock(p.mapColor(MapColor.COLOR_PURPLE).instabreak().noCollision()
                    .sound(SoundType.FUNGUS).lightLevel(s -> 6).noOcclusion().replaceable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED),
                    net.minecraft.world.phys.shapes.Shapes.or(Block.box(3, 8, 8, 11, 12, 16), Block.box(1, 1, 11, 15, 5, 16))));

    // M4 Radiant Beams, Stabilizing Gate, Unstable Wall, 5 Harmonizers, Purification & Shadow Sundial Doors
    public static final DeferredBlock<com.pryuan.mcslime.block.LightSourceBlock> LIGHT_SOURCE =
            BLOCKS.registerBlock("light_source", com.pryuan.mcslime.block.LightSourceBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.RadiantProjectorBlock> RADIANT_PROJECTOR =
            BLOCKS.registerBlock("radiant_projector", com.pryuan.mcslime.block.RadiantProjectorBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.LightOrbBlock> LIGHT_ORB =
            BLOCKS.registerBlock("light_orb", com.pryuan.mcslime.block.LightOrbBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.StabilizingGateBlock> STABILIZING_GATE =
            BLOCKS.registerBlock("stabilizing_gate", com.pryuan.mcslime.block.StabilizingGateBlock::new);
    /** SR2's walk-through stabilizing gate with its turning ring and rollers (the one above only locks the vaults; look: sheet 63, user 2026-12-24). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock> LABYRINTH_STABILIZING_GATE = BLOCKS.registerBlock("labyrinth_stabilizing_gate",
            p -> new com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock::light)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    /** The same machine for places whose ceiling is four blocks high (sheet 100). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock.Small> LABYRINTH_STABILIZING_GATE_SMALL = BLOCKS.registerBlock("labyrinth_stabilizing_gate_small",
            p -> new com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock.Small(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock::light)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.UnstablePortalBlock> UNSTABLE_PORTAL =
            BLOCKS.registerBlock("unstable_portal", com.pryuan.mcslime.block.UnstablePortalBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.UnstableWallBlock> UNSTABLE_WALL =
            BLOCKS.registerBlock("unstable_wall", com.pryuan.mcslime.block.UnstableWallBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.NullifierBlock> NULLIFIER =
            BLOCKS.registerBlock("nullifier", com.pryuan.mcslime.block.NullifierBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.HarmonizerBlock> HARMONIZER_GOLD =
            BLOCKS.registerBlock("harmonizer_gold", p -> new com.pryuan.mcslime.block.HarmonizerBlock("gold", MapColor.GOLD, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.HarmonizerBlock> HARMONIZER_BLUE =
            BLOCKS.registerBlock("harmonizer_blue", p -> new com.pryuan.mcslime.block.HarmonizerBlock("blue", MapColor.COLOR_BLUE, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.HarmonizerBlock> HARMONIZER_RED =
            BLOCKS.registerBlock("harmonizer_red", p -> new com.pryuan.mcslime.block.HarmonizerBlock("red", MapColor.COLOR_RED, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.HarmonizerBlock> HARMONIZER_VIOLET =
            BLOCKS.registerBlock("harmonizer_violet", p -> new com.pryuan.mcslime.block.HarmonizerBlock("violet", MapColor.COLOR_PURPLE, p));
    public static final DeferredBlock<com.pryuan.mcslime.block.HarmonizerBlock> HARMONIZER_EMERALD =
            BLOCKS.registerBlock("harmonizer_emerald", p -> new com.pryuan.mcslime.block.HarmonizerBlock("emerald", MapColor.EMERALD, p));
    /** 兩格高 Prisma 機關（投射器、光球、和諧鐘）的隱形上半格。 */
    public static final DeferredBlock<com.pryuan.mcslime.block.PrismaUpperBlock> PRISMA_UPPER =
            BLOCKS.registerBlock("prisma_upper", com.pryuan.mcslime.block.PrismaUpperBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.EnergyConduitBlock> ENERGY_CONDUIT =
            BLOCKS.registerBlock("energy_conduit", com.pryuan.mcslime.block.EnergyConduitBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.TarrGrowthBlock> TARR_GROWTH =
            BLOCKS.registerBlock("tarr_growth", com.pryuan.mcslime.block.TarrGrowthBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.PrismaCoreConsoleBlock> PRISMA_CORE_CONSOLE =
            BLOCKS.registerBlock("prisma_core_console", com.pryuan.mcslime.block.PrismaCoreConsoleBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.PrismaCoreTrophyBlock> PRISMA_CORE_TROPHY =
            BLOCKS.registerBlock("prisma_core_trophy", com.pryuan.mcslime.block.PrismaCoreTrophyBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.ShadowSundialDoorBlock> SHADOW_SUNDIAL_DOOR =
            BLOCKS.registerBlock("shadow_sundial_door", com.pryuan.mcslime.block.ShadowSundialDoorBlock::new);

    // M4 terrain: Grey Labyrinth building set (stairs/slabs share the brick textures) plus bronze, steel and cloud
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_STONE_BRICK_STAIRS =
            BLOCKS.registerBlock("labyrinth_stone_brick_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    LABYRINTH_STONE_BRICK.get().defaultBlockState(),
                    p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_STONE_BRICK_SLAB =
            BLOCKS.registerBlock("labyrinth_stone_brick_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_PALE_BRICK_STAIRS =
            BLOCKS.registerBlock("labyrinth_pale_brick_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    LABYRINTH_PALE_BRICK.get().defaultBlockState(),
                    p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_PALE_BRICK_SLAB =
            BLOCKS.registerBlock("labyrinth_pale_brick_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    /** Entry portal prism curtain: the always-lit iridescent sheet filling a Grey Labyrinth entry portal frame. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock> LABYRINTH_PRISM_CURTAIN =
            BLOCKS.registerBlock("labyrinth_prism_curtain", p -> new com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock(
                    p.mapColor(MapColor.DIAMOND).strength(-1.0F, 3600000.0F).sound(SoundType.AMETHYST)
                            .noCollision().noOcclusion().noLootTable().lightLevel(s -> 15)));
    public static final DeferredBlock<Block> LABYRINTH_BRONZE =
            BLOCKS.registerSimpleBlock("labyrinth_bronze",
                    p -> p.mapColor(MapColor.TERRACOTTA_BROWN).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER));
    public static final DeferredBlock<Block> LABYRINTH_STEEL =
            BLOCKS.registerSimpleBlock("labyrinth_steel",
                    p -> p.mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.METAL));
    // Arch kit: dark-tier stairs/slab and walls for all three brick tiers
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_DARK_BRICK_STAIRS =
            BLOCKS.registerBlock("labyrinth_dark_brick_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    LABYRINTH_DARK_BRICK.get().defaultBlockState(),
                    p.mapColor(MapColor.DEEPSLATE).strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_DARK_BRICK_SLAB =
            BLOCKS.registerBlock("labyrinth_dark_brick_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.DEEPSLATE).strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_DARK_BRICK_WALL =
            BLOCKS.registerBlock("labyrinth_dark_brick_wall", p -> new net.minecraft.world.level.block.WallBlock(
                    p.mapColor(MapColor.DEEPSLATE).strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS).forceSolidOn()));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_STONE_BRICK_WALL =
            BLOCKS.registerBlock("labyrinth_stone_brick_wall", p -> new net.minecraft.world.level.block.WallBlock(
                    p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_PALE_BRICK_WALL =
            BLOCKS.registerBlock("labyrinth_pale_brick_wall", p -> new net.minecraft.world.level.block.WallBlock(
                    p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE).forceSolidOn()));
    /** Pink cloud-sea puff: no collision, so a fall still drops through to the Y<=24 rescue. */
    public static final DeferredBlock<Block> LABYRINTH_CLOUD =
            BLOCKS.registerSimpleBlock("labyrinth_cloud",
                    p -> p.mapColor(MapColor.COLOR_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.WOOL)
                            .noCollision().noOcclusion().isViewBlocking((st, lv, ps, box) -> false).isSuffocating((st, lv, ps) -> false));
    /** Translucent walk-through cloud-sea tones for layered mounds: white tops, grey-blue mist, blue-lilac shade (地形 #94 L6). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCloudBlock> LABYRINTH_CLOUD_WHITE = BLOCKS.registerBlock("labyrinth_cloud_white",
            p -> new com.pryuan.mcslime.block.LabyrinthCloudBlock(p.mapColor(MapColor.SNOW).strength(-1.0F, 3600000.0F).sound(SoundType.WOOL)
                    .noCollision().noOcclusion().isViewBlocking((st, lv, ps, box) -> false).isSuffocating((st, lv, ps) -> false)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCloudBlock> LABYRINTH_CLOUD_MIST = BLOCKS.registerBlock("labyrinth_cloud_mist",
            p -> new com.pryuan.mcslime.block.LabyrinthCloudBlock(p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.WOOL)
                    .noCollision().noOcclusion().isViewBlocking((st, lv, ps, box) -> false).isSuffocating((st, lv, ps) -> false)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCloudBlock> LABYRINTH_CLOUD_SHADE = BLOCKS.registerBlock("labyrinth_cloud_shade",
            p -> new com.pryuan.mcslime.block.LabyrinthCloudBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.WOOL)
                    .noCollision().noOcclusion().isViewBlocking((st, lv, ps, box) -> false).isSuffocating((st, lv, ps) -> false)));

    // Powderfall glacier rework: the skyline's ice (low-noise SR2 look, see docs/art_spec_v7/terrain/paint_glacier_blocks.py)
    public static final DeferredBlock<Block> GLACIER_SNOW_CAP = BLOCKS.registerSimpleBlock("glacier_snow_cap",
            p -> p.mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.SNOW));
    /** Translucent flowing ice; its faces are self-lit in the model, so it glows faintly without casting light. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> GLACIER_ICE_CORE =
            BLOCKS.registerBlock("glacier_ice_core", p -> new net.minecraft.world.level.block.TransparentBlock(
                    p.mapColor(MapColor.ICE).strength(0.5F).sound(SoundType.GLASS).friction(0.98F).noOcclusion()
                            .isRedstoneConductor((st, lv, ps) -> false)
                            .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false)));
    public static final DeferredBlock<Block> CHISELED_MONOLITH_ICE = BLOCKS.registerSimpleBlock("chiseled_monolith_ice",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(0.8F).sound(SoundType.GLASS));
    public static final DeferredBlock<Block> CRACKED_GROUND_ICE = BLOCKS.registerSimpleBlock("cracked_ground_ice",
            p -> p.mapColor(MapColor.ICE).strength(0.6F).sound(SoundType.GLASS));
    // their chamfers: stairs and slabs the glacier skyline sets along exposed top edges
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> CHISELED_MONOLITH_ICE_STAIRS =
            BLOCKS.registerBlock("chiseled_monolith_ice_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    CHISELED_MONOLITH_ICE.get().defaultBlockState(), p.mapColor(MapColor.COLOR_BLUE).strength(0.8F).sound(SoundType.GLASS)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> CHISELED_MONOLITH_ICE_SLAB =
            BLOCKS.registerBlock("chiseled_monolith_ice_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.COLOR_BLUE).strength(0.8F).sound(SoundType.GLASS)));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> GLACIER_SNOW_CAP_STAIRS =
            BLOCKS.registerBlock("glacier_snow_cap_stairs", p -> new net.minecraft.world.level.block.StairBlock(
                    GLACIER_SNOW_CAP.get().defaultBlockState(), p.mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.SNOW)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> GLACIER_SNOW_CAP_SLAB =
            BLOCKS.registerBlock("glacier_snow_cap_slab", p -> new net.minecraft.world.level.block.SlabBlock(
                    p.mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.SNOW)));
    /** Glowing aurora seams in the gaps between the monoliths (light fixed at worldgen; mist at night, client side). */
    public static final DeferredBlock<com.pryuan.mcslime.block.AuroraCrackBlock> AURORA_CRACK =
            BLOCKS.registerBlock("aurora_crack", p -> new com.pryuan.mcslime.block.AuroraCrackBlock(
                    p.mapColor(MapColor.COLOR_CYAN).noCollision().instabreak().noOcclusion().sound(SoundType.AMETHYST)
                            .lightLevel(s -> 6).replaceable()));
    /** The pointed end the glacier skyline hangs under its sharp icicles. */
    public static final DeferredBlock<com.pryuan.mcslime.block.IcicleTipBlock> GLACIER_ICICLE_TIP =
            BLOCKS.registerBlock("glacier_icicle_tip", p -> new com.pryuan.mcslime.block.IcicleTipBlock(
                    p.mapColor(MapColor.ICE).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
                            .isRedstoneConductor((st, lv, ps) -> false).isSuffocating((st, lv, ps) -> false)
                            .isViewBlocking((st, lv, ps, box) -> false)));
    /** Pale, see-through, self-lit icicle ice: the hanging icicles of the glacier skyline. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> GLACIER_ICICLE =
            BLOCKS.registerBlock("glacier_icicle", p -> new net.minecraft.world.level.block.TransparentBlock(
                    p.mapColor(MapColor.ICE).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
                            .isRedstoneConductor((st, lv, ps) -> false)
                            .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false)));
    /** Opaque deep-blue glacier ice: the core the skyline's translucent ice shell is laid over. */
    public static final DeferredBlock<Block> GLACIER_DEEP_ICE = BLOCKS.registerSimpleBlock("glacier_deep_ice",
            p -> p.mapColor(MapColor.ICE).strength(0.8F).sound(SoundType.GLASS));

    // ---- Rainbow Fields reshape (SR2 art language): pink coral shore pillars, emerald cypress, glowing blossom vines
    public static final DeferredBlock<Block> RF_CORAL_ROCK = BLOCKS.registerSimpleBlock("rf_coral_rock",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(1.2F, 4.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> RF_CORAL_ROCK_LIGHT = BLOCKS.registerSimpleBlock("rf_coral_rock_light",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(1.2F, 4.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> RF_CYPRESS_LEAVES = BLOCKS.registerBlock("rf_cypress_leaves",
            p -> new com.pryuan.mcslime.block.CypressLeavesBlock(p.mapColor(MapColor.EMERALD).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false)));
    public static final DeferredBlock<Block> RF_BONSAI_LEAVES = BLOCKS.registerBlock("rf_bonsai_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_PINK).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false)));

    // Ember Valley reshape (SR2 art language): mod blocks in place of the last vanilla blocks on the island
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> EV_CHARWOOD_LOG =
            BLOCKS.registerBlock("ev_charwood_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_GRAY).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> EV_AMBER_LOG =
            BLOCKS.registerBlock("ev_amber_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> EV_PALM_LOG =
            BLOCKS.registerBlock("ev_palm_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_BROWN).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<Block> EV_MAGMA_CRACK = BLOCKS.registerSimpleBlock("ev_magma_crack",
            p -> p.mapColor(MapColor.NETHER).strength(1.5F).sound(SoundType.BASALT).lightLevel(st -> 6));
    public static final DeferredBlock<Block> EV_AMBER_GLOW = BLOCKS.registerSimpleBlock("ev_amber_glow",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.SHROOMLIGHT).lightLevel(st -> 15));
    public static final DeferredBlock<Block> EV_PALM_LEAVES = BLOCKS.registerSimpleBlock("ev_palm_leaves",
            p -> p.mapColor(MapColor.COLOR_GREEN).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false));

    // Powderfall Bluffs: the two SR2 tree species (icetree = crimson spruce, magmaPalmTree = magma palm)
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> CRIMSON_SPRUCE_LOG =
            BLOCKS.registerBlock("crimson_spruce_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<Block> CRIMSON_SPRUCE_LEAVES = BLOCKS.registerBlock("crimson_spruce_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_RED).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> MAGMA_PALM_LOG =
            BLOCKS.registerBlock("magma_palm_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_BLUE).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<Block> MAGMA_PALM_LEAVES = BLOCKS.registerSimpleBlock("magma_palm_leaves",
            p -> p.mapColor(MapColor.COLOR_GREEN).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false));
    public static final DeferredBlock<Block> MAGMA_PALM_FROND_TIP = BLOCKS.registerSimpleBlock("magma_palm_frond_tip",
            p -> p.mapColor(MapColor.CRIMSON_NYLIUM).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .isSuffocating((st, lv, ps) -> false).isViewBlocking((st, lv, ps, box) -> false));
    public static final DeferredBlock<Block> EV_OCHRE_POPPY = BLOCKS.registerSimpleBlock("ev_ochre_poppy",
            p -> p.mapColor(MapColor.COLOR_ORANGE).noCollision().instabreak().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> EV_SUN_DAISY = BLOCKS.registerSimpleBlock("ev_sun_daisy",
            p -> p.mapColor(MapColor.COLOR_YELLOW).noCollision().instabreak().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> EV_TEAL_BELL = BLOCKS.registerSimpleBlock("ev_teal_bell",
            p -> p.mapColor(MapColor.COLOR_CYAN).noCollision().instabreak().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> EV_AMBER_TUFT = BLOCKS.registerSimpleBlock("ev_amber_tuft",
            p -> p.mapColor(MapColor.COLOR_ORANGE).noCollision().instabreak().replaceable().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));

    // Starlight Strand reshape (SR2 art language): mod blocks in place of the last vanilla blocks on the strand
    public static final DeferredBlock<Block> SS_PINK_ROCK = BLOCKS.registerSimpleBlock("ss_pink_rock",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(1.5F, 6.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_MAGENTA_ROCK = BLOCKS.registerSimpleBlock("ss_magenta_rock",
            p -> p.mapColor(MapColor.COLOR_MAGENTA).strength(1.5F, 6.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_BLUE_ROCK = BLOCKS.registerSimpleBlock("ss_blue_rock",
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F, 6.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_CYAN_ROCK = BLOCKS.registerSimpleBlock("ss_cyan_rock",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(1.5F, 6.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_WHITE_ROCK = BLOCKS.registerSimpleBlock("ss_white_rock",
            p -> p.mapColor(MapColor.SNOW).strength(1.5F, 6.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_PINK_SAND = BLOCKS.registerSimpleBlock("ss_pink_sand",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> SS_BLUE_SAND = BLOCKS.registerSimpleBlock("ss_blue_sand",
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> SS_MANGROVE_WOOD =
            BLOCKS.registerBlock("ss_mangrove_wood", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0F).sound(SoundType.CHERRY_WOOD)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> SS_PUFFBALL_LOG =
            BLOCKS.registerBlock("ss_puffball_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
                    p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(2.0F).sound(SoundType.CHERRY_WOOD)));
    public static final DeferredBlock<Block> SS_STAR_GLOW = BLOCKS.registerSimpleBlock("ss_star_glow",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(1.0F).sound(SoundType.AMETHYST).lightLevel(st -> 15));
    public static final DeferredBlock<Block> SS_SPIRAL_SHROOM = BLOCKS.registerSimpleBlock("ss_spiral_shroom",
            p -> p.mapColor(MapColor.COLOR_PURPLE).noCollision().instabreak().sound(SoundType.FUNGUS).lightLevel(st -> 4)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));

    // Starlight Strand: the Grey Labyrinth wall as SR2 builds it (huge smooth stones), unbreakable like the labyrinth bricks
    public static final DeferredBlock<Block> SS_RUIN_STONE = BLOCKS.registerSimpleBlock("ss_ruin_stone",
            p -> p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> SS_RUIN_STONE_PALE = BLOCKS.registerSimpleBlock("ss_ruin_stone_pale",
            p -> p.mapColor(MapColor.SNOW).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> SS_RUIN_STONE_ROSE = BLOCKS.registerSimpleBlock("ss_ruin_stone_rose",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> SS_RUIN_SEAM = BLOCKS.registerSimpleBlock("ss_ruin_seam",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> SS_RUIN_CARVING = BLOCKS.registerSimpleBlock("ss_ruin_carving",
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    /** The glowing carved seal in the Flutter Gordo's wall: blown out when the Gordo bursts (RiftWallBurst). */
    public static final DeferredBlock<Block> SS_RIFT_SEAL = BLOCKS.registerSimpleBlock("ss_rift_seal",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE).lightLevel(st -> 7));
    public static final DeferredBlock<Block> STARLIGHT_VIOLET_LEAVES = BLOCKS.registerBlock("starlight_violet_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion()));

    // island-own blocks for spots that borrowed another island's block (docs/art_spec_v7/terrain/worldgen_block_audit.md)
    public static final DeferredBlock<Block> SS_PINK_TUFT = BLOCKS.registerSimpleBlock("ss_pink_tuft",
            p -> p.mapColor(MapColor.COLOR_PINK).noCollision().instabreak().replaceable().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> SS_BLUE_TUFT = BLOCKS.registerSimpleBlock("ss_blue_tuft",
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noCollision().instabreak().replaceable().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> SS_DUNE_TUFT = BLOCKS.registerSimpleBlock("ss_dune_tuft",
            p -> p.mapColor(MapColor.SAND).noCollision().instabreak().replaceable().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final DeferredBlock<Block> PB_SPIRE_LEAVES = BLOCKS.registerBlock("pb_spire_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_CYAN).strength(0.2F).sound(SoundType.GRASS).noOcclusion()));
    public static final DeferredBlock<Block> PB_FROST_SHRUB = BLOCKS.registerBlock("pb_frost_shrub",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_BLUE).strength(0.2F).sound(SoundType.AZALEA_LEAVES)));
    public static final DeferredBlock<Block> PB_FROST_FLOWER = BLOCKS.registerSimpleBlock("pb_frost_flower",
            p -> p.mapColor(MapColor.ICE).noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 5));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> RF_BONSAI_LOG = BLOCKS.registerBlock("rf_bonsai_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
            p.mapColor(MapColor.TERRACOTTA_PINK).strength(2.0F).sound(SoundType.CHERRY_WOOD)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> RF_CYPRESS_LOG = BLOCKS.registerBlock("rf_cypress_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(
            p.mapColor(MapColor.TERRACOTTA_BROWN).strength(2.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<Block> SS_GOLDEN_SAND = BLOCKS.registerSimpleBlock("ss_golden_sand",
            p -> p.mapColor(MapColor.GOLD).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> SS_SANDSTONE = BLOCKS.registerSimpleBlock("ss_sandstone",
            p -> p.mapColor(MapColor.SAND).strength(0.8F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_SANDSTONE_AMBER = BLOCKS.registerSimpleBlock("ss_sandstone_amber",
            p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.25F, 4.2F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_SANDSTONE_ROSE = BLOCKS.registerSimpleBlock("ss_sandstone_rose",
            p -> p.mapColor(MapColor.TERRACOTTA_PINK).strength(1.25F, 4.2F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SS_CAVE_ROCK = BLOCKS.registerSimpleBlock("ss_cave_rock",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    // SR2 cave rock, shared by every cave in the mod (paint_sr2_cave_rock.py)
    public static final DeferredBlock<Block> SR2_CAVE_WALL = BLOCKS.registerSimpleBlock("sr2_cave_wall",
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_CAVE_FLOOR = BLOCKS.registerSimpleBlock("sr2_cave_floor",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> SR2_CAVE_ROOF = BLOCKS.registerSimpleBlock("sr2_cave_roof",
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EV_CAVE_PLATE_ROCK = BLOCKS.registerSimpleBlock("ev_cave_plate_rock",
            p -> p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EV_CAVE_PLATE_ROCK_VIOLET = BLOCKS.registerSimpleBlock("ev_cave_plate_rock_violet",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_BOULDER_ROCK_VIOLET = BLOCKS.registerSimpleBlock("ember_boulder_rock_violet",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EMBER_BOULDER_ROCK_DARK_VIOLET = BLOCKS.registerSimpleBlock("ember_boulder_rock_dark_violet",
            p -> p.mapColor(MapColor.TERRACOTTA_BLUE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> PB_CAVE_ICE_ROCK = BLOCKS.registerSimpleBlock("pb_cave_ice_rock",
            p -> p.mapColor(MapColor.ICE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> PB_CAVE_ICE_FLOOR = BLOCKS.registerSimpleBlock("pb_cave_ice_floor",
            p -> p.mapColor(MapColor.ICE).strength(1.2F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> EV_CAVE_LAVA_SEAM = BLOCKS.registerSimpleBlock("ev_cave_lava_seam",
            p -> p.mapColor(MapColor.COLOR_RED).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(st -> 9));
    public static final DeferredBlock<Block> EV_CAVE_LAVA_SEAM_VERTICAL = BLOCKS.registerSimpleBlock("ev_cave_lava_seam_vertical",
            p -> p.mapColor(MapColor.COLOR_RED).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(st -> 9));
    public static final DeferredBlock<Block> EV_CAVE_LAVA_SEAM_CROSS = BLOCKS.registerSimpleBlock("ev_cave_lava_seam_cross",
            p -> p.mapColor(MapColor.COLOR_RED).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(st -> 9));
    public static final DeferredBlock<com.pryuan.mcslime.block.GlowVineBlock> RF_GLOW_VINE =
            BLOCKS.registerBlock("rf_glow_vine", p -> new com.pryuan.mcslime.block.GlowVineBlock(
                    p.mapColor(MapColor.COLOR_PINK).noCollision().instabreak().sound(SoundType.CAVE_VINES)
                            .lightLevel(st -> 9).noOcclusion().replaceable()));

    // --- portal flow (terrain-fixes4): a Gordo's solid bulk (the switch is the texture session's PORTAL_SWITCH)
    public static final DeferredBlock<com.pryuan.mcslime.block.GordoBarrierBlock> GORDO_BARRIER =
            BLOCKS.registerBlock("gordo_barrier", com.pryuan.mcslime.block.GordoBarrierBlock::new);
    // --- the vault's floor seal (vault-ice-cave): the statues sink it into the ice crystal cave under the floor
    public static final DeferredBlock<com.pryuan.mcslime.block.VaultSealBlock> VAULT_SEAL =
            BLOCKS.registerBlock("vault_seal", com.pryuan.mcslime.block.VaultSealBlock::new);
    public static final DeferredBlock<com.pryuan.mcslime.block.VaultSealCoreBlock> VAULT_SEAL_CORE =
            BLOCKS.registerBlock("vault_seal_core", com.pryuan.mcslime.block.VaultSealCoreBlock::new);
    /** The rainbow in a Grey Labyrinth gateway arch, lit by the beam receiver's flag (RainbowArch). */
    public static final DeferredBlock<com.pryuan.mcslime.block.RainbowArchVeilBlock> RAINBOW_ARCH_VEIL =
            BLOCKS.registerBlock("rainbow_arch_veil", com.pryuan.mcslime.block.RainbowArchVeilBlock::new);
    /** Grey Labyrinth windmill hub (SR2 labyWindmill02): the axle on a tower face; its block entity's renderer turns three
     *  gold openwork blades (3-block radius) in front of it. Terrain's windmill towers place it, FACING out of the wall. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWindmillHubBlock> LABYRINTH_WINDMILL_HUB = BLOCKS.registerBlock("labyrinth_windmill_hub",
            p -> new com.pryuan.mcslime.block.LabyrinthWindmillHubBlock(p.mapColor(MapColor.GOLD).strength(2.0F, 6.0F)
                    .sound(SoundType.COPPER).noOcclusion(),
                    net.minecraft.world.phys.shapes.Shapes.or(Block.box(4, 4, 15, 12, 12, 16), Block.box(6, 6, 8, 10, 10, 15))));
    /** The rainbow arch's keystone: labyrinth stone carved with a slime's face (unbreakable, like the other labyrinth bricks). */
    public static final DeferredBlock<Block> CHISELED_LABYRINTH_BRICK =
            BLOCKS.registerSimpleBlock("chiseled_labyrinth_brick",
                    p -> p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    /** A labyrinth stone brick stair in a gate's rainbow plane: the rainbow fills the cell's empty part while the gate is open. */
    public static final DeferredBlock<com.pryuan.mcslime.block.RainbowStairBlock> RAINBOW_LABYRINTH_STONE_BRICK_STAIRS =
            BLOCKS.registerBlock("rainbow_labyrinth_stone_brick_stairs", p -> new com.pryuan.mcslime.block.RainbowStairBlock(
                    LABYRINTH_STONE_BRICK.get().defaultBlockState(),
                    p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noLootTable()));
    // ---- Grey Labyrinth L3 new blocks (labyrinth spec 4.7). Ids are fixed: the zone builders (L4–L8) use them.
    /** stone_bricks skeleton, the Lava Depths walls (video 9:12, 9:16). */
    public static final DeferredBlock<Block> LABYRINTH_WINE_BRICK = BLOCKS.registerSimpleBlock("labyrinth_wine_brick",
            p -> p.mapColor(MapColor.TERRACOTTA_RED).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_WINE_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_wine_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_WINE_BRICK.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_RED).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_WINE_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_wine_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_RED).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_WINE_BRICK_WALL = BLOCKS.registerBlock("labyrinth_wine_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_RED).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    /** tuff_bricks skeleton, the Waterworks walls (7:42, 7:48). */
    public static final DeferredBlock<Block> LABYRINTH_INDIGO_BRICK = BLOCKS.registerSimpleBlock("labyrinth_indigo_brick",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.TUFF_BRICKS));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_INDIGO_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_indigo_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_INDIGO_BRICK.get().defaultBlockState(), p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.TUFF_BRICKS)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_INDIGO_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_indigo_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.TUFF_BRICKS)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_INDIGO_BRICK_WALL = BLOCKS.registerBlock("labyrinth_indigo_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.TUFF_BRICKS).forceSolidOn()));
    /** end_stone_bricks skeleton, the Impossible Sky ruins (8:17, 10:06). */
    public static final DeferredBlock<Block> LABYRINTH_CREAM_BRICK = BLOCKS.registerSimpleBlock("labyrinth_cream_brick",
            p -> p.mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_CREAM_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_cream_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_CREAM_BRICK.get().defaultBlockState(), p.mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_CREAM_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_cream_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_CREAM_BRICK_WALL = BLOCKS.registerBlock("labyrinth_cream_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    /** Impossible Sky height gradient over labyrinth_cream_brick (ground, grey-blue): dusk -> rose -> blush (the wall pink),
     *  same brick pattern, chosen by world height with dithered bands (地形 #94 L6). */
    public static final DeferredBlock<Block> LABYRINTH_DUSK_BRICK = BLOCKS.registerSimpleBlock("labyrinth_dusk_brick",
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_DUSK_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_dusk_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_DUSK_BRICK.get().defaultBlockState(), p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_DUSK_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_dusk_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_DUSK_BRICK_WALL = BLOCKS.registerBlock("labyrinth_dusk_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<Block> LABYRINTH_ROSE_BRICK = BLOCKS.registerSimpleBlock("labyrinth_rose_brick",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_ROSE_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_rose_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_ROSE_BRICK.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_ROSE_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_rose_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_ROSE_BRICK_WALL = BLOCKS.registerBlock("labyrinth_rose_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<Block> LABYRINTH_BLUSH_BRICK = BLOCKS.registerSimpleBlock("labyrinth_blush_brick",
            p -> p.mapColor(MapColor.TERRACOTTA_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_BLUSH_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_blush_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_BLUSH_BRICK.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_BLUSH_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_blush_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_BLUSH_BRICK_WALL = BLOCKS.registerBlock("labyrinth_blush_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    /** Impossible Sky path decks and plazas: large grey-blue paving slabs, connected + random (地形 #94 L6). */
    public static final DeferredBlock<Block> LABYRINTH_SKY_PAVING = BLOCKS.registerSimpleBlock("labyrinth_sky_paving",
            p -> p.mapColor(MapColor.TERRACOTTA_CYAN).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_SKY_PAVING_STAIRS = BLOCKS.registerBlock("labyrinth_sky_paving_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_SKY_PAVING.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_CYAN).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_SKY_PAVING_SLAB = BLOCKS.registerBlock("labyrinth_sky_paving_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_CYAN).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    /** Impossible Sky (L6) cream-pink stone, SR2-like smooth ashlar: docs/art_spec_v7/labyrinth_l6/paint_sky_stone.py. */
    public static final DeferredBlock<Block> LABYRINTH_SKY_ASHLAR = BLOCKS.registerSimpleBlock("labyrinth_sky_ashlar",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_SKY_ASHLAR_STAIRS = BLOCKS.registerBlock("labyrinth_sky_ashlar_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_SKY_ASHLAR.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_SKY_ASHLAR_SLAB = BLOCKS.registerBlock("labyrinth_sky_ashlar_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_SKY_ASHLAR_WALL = BLOCKS.registerBlock("labyrinth_sky_ashlar_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<Block> LABYRINTH_SKY_COURSING = BLOCKS.registerSimpleBlock("labyrinth_sky_coursing",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_SKY_COURSING_STAIRS = BLOCKS.registerBlock("labyrinth_sky_coursing_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_SKY_COURSING.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_SKY_COURSING_SLAB = BLOCKS.registerBlock("labyrinth_sky_coursing_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_SKY_COURSING_WALL = BLOCKS.registerBlock("labyrinth_sky_coursing_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<Block> LABYRINTH_SKY_SMOOTH = BLOCKS.registerSimpleBlock("labyrinth_sky_smooth",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_SKY_SMOOTH_STAIRS = BLOCKS.registerBlock("labyrinth_sky_smooth_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_SKY_SMOOTH.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_SKY_SMOOTH_SLAB = BLOCKS.registerBlock("labyrinth_sky_smooth_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_SKY_SMOOTH_WALL = BLOCKS.registerBlock("labyrinth_sky_smooth_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).forceSolidOn()));
    public static final DeferredBlock<Block> LABYRINTH_SKY_CORNICE = BLOCKS.registerSimpleBlock("labyrinth_sky_cornice",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> LABYRINTH_SKY_PILASTER = BLOCKS.registerBlock("labyrinth_sky_pilaster",
            p -> new net.minecraft.world.level.block.RotatedPillarBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> LABYRINTH_SKY_VOUSSOIR = BLOCKS.registerBlock("labyrinth_sky_voussoir",
            p -> new net.minecraft.world.level.block.RotatedPillarBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> LABYRINTH_SKY_KEYSTONE = BLOCKS.registerSimpleBlock("labyrinth_sky_keystone",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    /** Curved arch shoulder (quarter circle cut): turns a square opening into a round inverted U. See ArchStoneBlock. */
    public static final DeferredBlock<com.pryuan.mcslime.block.ArchStoneBlock> LABYRINTH_SKY_ARCH = BLOCKS.registerBlock("labyrinth_sky_arch",
            p -> new com.pryuan.mcslime.block.ArchStoneBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<Block> LABYRINTH_SKY_COPPER_BAND = BLOCKS.registerSimpleBlock("labyrinth_sky_copper_band",
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER));
    /** quartz_bricks skeleton, the Dream Land ruins (9:35). */
    public static final DeferredBlock<Block> LABYRINTH_LILAC_BRICK = BLOCKS.registerSimpleBlock("labyrinth_lilac_brick",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_LILAC_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_lilac_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_LILAC_BRICK.get().defaultBlockState(), p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_LILAC_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_lilac_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_LILAC_BRICK_WALL = BLOCKS.registerBlock("labyrinth_lilac_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE).forceSolidOn()));
    /** Lava exit gate brick (L1 #103): lilac_brick's layout in warm grey-peach, same lightness as the Dream gate's lilac. */
    public static final DeferredBlock<Block> LABYRINTH_EMBER_BRICK = BLOCKS.registerSimpleBlock("labyrinth_ember_brick",
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_EMBER_BRICK_STAIRS = BLOCKS.registerBlock("labyrinth_ember_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_EMBER_BRICK.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_EMBER_BRICK_SLAB = BLOCKS.registerBlock("labyrinth_ember_brick_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_EMBER_BRICK_WALL = BLOCKS.registerBlock("labyrinth_ember_brick_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE).forceSolidOn()));
    public static final DeferredBlock<Block> DREAM_GRASS_BLOCK = BLOCKS.registerSimpleBlock("dream_grass_block",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.GRASS));
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberTealTuftBlock> DREAM_TUFT = BLOCKS.registerBlock("dream_tuft",
            p -> new com.pryuan.mcslime.block.EmberTealTuftBlock(p.mapColor(MapColor.COLOR_PURPLE).replaceable().noCollision().instabreak()
                    .sound(SoundType.GRASS).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    /** The Dream Land's purple puff-ball tree crowns (9:47): leaf-like, see-through between the puffs, never decays. */
    public static final DeferredBlock<Block> DREAM_CANOPY = BLOCKS.registerBlock("dream_canopy",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.AZALEA_LEAVES).noOcclusion()
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));
    public static final DeferredBlock<com.pryuan.mcslime.block.GlowVineBlock> DREAM_WISTERIA = BLOCKS.registerBlock("dream_wisteria",
            p -> new com.pryuan.mcslime.block.GlowVineBlock(p.mapColor(MapColor.COLOR_PURPLE).noCollision().instabreak()
                    .sound(SoundType.CAVE_VINES).noOcclusion().replaceable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeBlock> LABYRINTH_PIPE = BLOCKS.registerBlock("labyrinth_pipe",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 13.5));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeBlock> LABYRINTH_PIPE_RING = BLOCKS.registerBlock("labyrinth_pipe_ring",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 16.0));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeBendBlock> LABYRINTH_PIPE_BEND = BLOCKS.registerBlock("labyrinth_pipe_bend",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeBendBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    // ---- Shared Labyrinth brass frame pieces (SR2 ALl5YeG1MZw t=2037 round door frames, 2040/2062 hoops, 2159 windmill
    // edges). Textures and models: docs/art_spec_v7/labyrinth_brass/paint_brass_frame.py.
    public static final DeferredBlock<Block> LABYRINTH_BRASS_BLOCK = BLOCKS.registerSimpleBlock("labyrinth_brass_block",
            p -> p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_BRASS_STAIRS = BLOCKS.registerBlock("labyrinth_brass_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_BRASS_BLOCK.get().defaultBlockState(), p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_BRASS_SLAB = BLOCKS.registerBlock("labyrinth_brass_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> LABYRINTH_BRASS_WALL = BLOCKS.registerBlock("labyrinth_brass_wall",
            p -> new net.minecraft.world.level.block.WallBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).forceSolidOn()));
    /** Brass band against a face, 4-14 px wide by what it wraps (collision at most 8 px): tower and pillar hoops, blade edges ({@link com.pryuan.mcslime.block.LabyrinthBrassBandBlock#hoopState}). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassBandBlock> LABYRINTH_BRASS_BAND = BLOCKS.registerBlock("labyrinth_brass_band",
            p -> new com.pryuan.mcslime.block.LabyrinthBrassBandBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** Round frames 2–9 blocks across (6–9: crest frames), one block per cell ({@link com.pryuan.mcslime.block.LabyrinthBrassRingBlock#place}). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D2 = BLOCKS.registerBlock("labyrinth_brass_ring_d2",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(2, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D3 = BLOCKS.registerBlock("labyrinth_brass_ring_d3",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(3, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D4 = BLOCKS.registerBlock("labyrinth_brass_ring_d4",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(4, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D5 = BLOCKS.registerBlock("labyrinth_brass_ring_d5",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(5, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D6 = BLOCKS.registerBlock("labyrinth_brass_ring_d6",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(6, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D7 = BLOCKS.registerBlock("labyrinth_brass_ring_d7",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(7, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D8 = BLOCKS.registerBlock("labyrinth_brass_ring_d8",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(8, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D9 = BLOCKS.registerBlock("labyrinth_brass_ring_d9",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(9, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));

    /** Gigi's big window in the Prisma Core's hall, its lines in one model, one block per cell; no item of its own. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthGigiWindowBlock> LABYRINTH_GIGI_WINDOW = BLOCKS.registerBlock("labyrinth_gigi_window",
            p -> new com.pryuan.mcslime.block.LabyrinthGigiWindowBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D11 = BLOCKS.registerBlock("labyrinth_brass_ring_d11",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(11, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D13 = BLOCKS.registerBlock("labyrinth_brass_ring_d13",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(13, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D15 = BLOCKS.registerBlock("labyrinth_brass_ring_d15",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(15, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D17 = BLOCKS.registerBlock("labyrinth_brass_ring_d17",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(17, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The same ring with a frame 14 px wide; its upper half on two legs is the arch round the Fire River's door (sheet 104). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> LABYRINTH_BRASS_RING_D7W14 = BLOCKS.registerBlock("labyrinth_brass_ring_d7w14",
            p -> com.pryuan.mcslime.block.LabyrinthBrassRingBlock.create(7, 14, p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The rounded corner of a square frame, between two bands and as wide as they are. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBrassCornerBlock> LABYRINTH_BRASS_CORNER = BLOCKS.registerBlock("labyrinth_brass_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthBrassCornerBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The round plate with the sign of lava over a bronze gate; it glows once the gate is open (sheet 104). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthSymbolPlateBlock> LABYRINTH_SYMBOL_PLATE = BLOCKS.registerBlock("labyrinth_symbol_plate",
            p -> new com.pryuan.mcslime.block.LabyrinthSymbolPlateBlock(p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));

    /** The round bronze plate with a sleeping slime's face, frame and all, one block per cell; no item of its own. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthSlimeFaceBlock> LABYRINTH_SLIME_FACE = BLOCKS.registerBlock("labyrinth_slime_face",
            p -> new com.pryuan.mcslime.block.LabyrinthSlimeFaceBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noLootTable()));

    /** The brass ring block for a diameter of 2–9, 11, 13, 15 or 17 blocks (6 and up are crest frames). */
    public static com.pryuan.mcslime.block.LabyrinthBrassRingBlock labyrinthBrassRing(int diameter) {
        return switch (diameter) {
            case 2 -> LABYRINTH_BRASS_RING_D2.get();
            case 3 -> LABYRINTH_BRASS_RING_D3.get();
            case 4 -> LABYRINTH_BRASS_RING_D4.get();
            case 5 -> LABYRINTH_BRASS_RING_D5.get();
            case 6 -> LABYRINTH_BRASS_RING_D6.get();
            case 7 -> LABYRINTH_BRASS_RING_D7.get();
            case 8 -> LABYRINTH_BRASS_RING_D8.get();
            case 9 -> LABYRINTH_BRASS_RING_D9.get();
            case 11 -> LABYRINTH_BRASS_RING_D11.get();
            case 13 -> LABYRINTH_BRASS_RING_D13.get();
            case 15 -> LABYRINTH_BRASS_RING_D15.get();
            case 17 -> LABYRINTH_BRASS_RING_D17.get();
            default -> throw new IllegalArgumentException("brass ring diameter " + diameter);
        };
    }

    /** All of the round frames, those of another width ({@link com.pryuan.mcslime.block.BrassRingMath#WIDE}) last. */
    public static java.util.List<com.pryuan.mcslime.block.LabyrinthBrassRingBlock> labyrinthBrassRings() {
        return java.util.stream.Stream.concat(java.util.Arrays.stream(com.pryuan.mcslime.block.BrassRingMath.SIZES).mapToObj(McSlimeBlocks::labyrinthBrassRing),
                java.util.stream.Stream.of(LABYRINTH_BRASS_RING_D7W14.get())).toList();
    }
    /** The open half-pipe the spouts', sluices' and statue's fluid runs in (user: 「一條圓弧水管」). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeTroughBlock> LABYRINTH_PIPE_TROUGH = BLOCKS.registerBlock("labyrinth_pipe_trough",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeTroughBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The brass fittings on the 2 x 2 pipes: a cap on a blind end, a grate on a mouth, a flange on the wall (SR2 labyPipeDecoCap / Grate / ConnectorWall). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeFittingBlock> LABYRINTH_PIPE_CAP = BLOCKS.registerBlock("labyrinth_pipe_cap",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeFittingBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 13, 0));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeFittingBlock> LABYRINTH_PIPE_GRATE = BLOCKS.registerBlock("labyrinth_pipe_grate",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeFittingBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 3, 0));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeFittingBlock> LABYRINTH_PIPE_FLANGE = BLOCKS.registerBlock("labyrinth_pipe_flange",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeFittingBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 15, 4));   // the sleeve 15 deep: never a full-collision block
    /** More 2 x 2 pipe fittings (SR2 labyPipeSupport_01, labyPipe01_glassPort, labyPipe01_burst): a clamp over a pipe on the floor, a window in its top, a burst end. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeFittingBlock> LABYRINTH_PIPE_SUPPORT = BLOCKS.registerBlock("labyrinth_pipe_support",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeFittingBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noCollision(), 0, 0));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipePortBlock> LABYRINTH_PIPE_PORT = BLOCKS.registerBlock("labyrinth_pipe_port",
            p -> new com.pryuan.mcslime.block.LabyrinthPipePortBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion(), 13.5));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeBurstBlock> LABYRINTH_PIPE_BURST = BLOCKS.registerBlock("labyrinth_pipe_burst",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeBurstBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    // SR2's Shadow Plort collector (objLabyShadowPlortCollector): fed Shadow Plorts, it gives its reward once
    public static final DeferredBlock<com.pryuan.mcslime.block.ShadowPlortCollectorBlock> SHADOW_PLORT_COLLECTOR = BLOCKS.registerBlock("shadow_plort_collector",
            p -> new com.pryuan.mcslime.block.ShadowPlortCollectorBlock(p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.GiantLilyPadBlock> GIANT_LILY_PAD = BLOCKS.registerBlock("giant_lily_pad",
            p -> new com.pryuan.mcslime.block.GiantLilyPadBlock(p.mapColor(MapColor.PLANT).strength(-1.0F, 3600000.0F).sound(SoundType.LILY_PAD).noOcclusion()));
    public static final DeferredBlock<Block> LABYRINTH_CORAL_BLOCK = BLOCKS.registerSimpleBlock("labyrinth_coral_block",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(-1.0F, 3600000.0F).sound(SoundType.CORAL_BLOCK));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_CORAL = BLOCKS.registerBlock("labyrinth_coral",
            p -> new com.pryuan.mcslime.block.LabyrinthCoralBlock(p.mapColor(MapColor.COLOR_PINK).noCollision().instabreak().sound(SoundType.WET_GRASS),
                    Block.box(2.0, 0.0, 2.0, 14.0, 15.0, 14.0)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_CORAL_FAN = BLOCKS.registerBlock("labyrinth_coral_fan",
            p -> new com.pryuan.mcslime.block.LabyrinthCoralBlock(p.mapColor(MapColor.COLOR_PINK).noCollision().instabreak().sound(SoundType.WET_GRASS),
                    Block.box(2.0, 0.0, 2.0, 14.0, 4.0, 14.0)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_ANEMONE = BLOCKS.registerBlock("labyrinth_anemone",
            p -> new com.pryuan.mcslime.block.LabyrinthCoralBlock(p.mapColor(MapColor.COLOR_CYAN).noCollision().instabreak().sound(SoundType.WET_GRASS),
                    Block.box(3.0, 0.0, 3.0, 13.0, 12.0, 13.0)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LavaPlantPotBlock> POTTED_LAVA_PLANT = BLOCKS.registerBlock("potted_lava_plant",
            p -> new com.pryuan.mcslime.block.LavaPlantPotBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.DECORATED_POT)
                    .noOcclusion().lightLevel(s -> 10)));
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> TERRARIUM_GLASS = BLOCKS.registerBlock("terrarium_glass",
            p -> new net.minecraft.world.level.block.TransparentBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((s, l, q, e) -> false).isRedstoneConductor((s, l, q) -> false)
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));
    /** The glass of the sky garden's dome: pale green, its frame hardly to be seen, every side as bright as the top. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> LABYRINTH_DOME_GLASS = BLOCKS.registerBlock("labyrinth_dome_glass",
            p -> new net.minecraft.world.level.block.TransparentBlock(p.mapColor(MapColor.GLOW_LICHEN).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((s, l, q, e) -> false).isRedstoneConductor((s, l, q) -> false)
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));
    /** Lava stands behind it: the panes of the lava zone, clear orange as SR2 has them. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> LABYRINTH_EMBER_GLASS = BLOCKS.registerBlock("labyrinth_ember_glass",
            p -> new net.minecraft.world.level.block.TransparentBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((s, l, q, e) -> false).isRedstoneConductor((s, l, q) -> false)
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> LABYRINTH_ASH_GLASS = BLOCKS.registerBlock("labyrinth_ash_glass",
            p -> new net.minecraft.world.level.block.TransparentBlock(p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((s, l, q, e) -> false).isRedstoneConductor((s, l, q) -> false)
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));
    /** The greenhouse's glass display case (11:14): copper posts on a dark plinth, a dream tuft growing inside. */
    public static final DeferredBlock<Block> TERRARIUM_DISPLAY = BLOCKS.registerSimpleBlock("terrarium_display",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion());

    /** Dream Land's lilac soil, under its purple grass on the islands. */
    public static final DeferredBlock<Block> DREAM_SOIL = BLOCKS.registerSimpleBlock("dream_soil",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.ROOTED_DIRT));
    /** Labyrinth bounce bloom: flings whoever walks onto it up to the island terraces. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBounceBloomBlock> LABYRINTH_BOUNCE_BLOOM = BLOCKS.registerBlock("labyrinth_bounce_bloom",
            p -> new com.pryuan.mcslime.block.LabyrinthBounceBloomBlock(p.mapColor(MapColor.COLOR_PINK).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.AZALEA_LEAVES).noCollision().noOcclusion()));
    /** Labyrinth lamp bloom: a dim bud that opens and lights up when a player comes near. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBloomBlock> LABYRINTH_LAMP_BLOOM = BLOCKS.registerBlock("labyrinth_lamp_bloom",
            p -> new com.pryuan.mcslime.block.LabyrinthLampBloomBlock(p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.CAVE_VINES).noCollision().noOcclusion()));
    /** Labyrinth capsule lamp (SR2 entry routes; RPOdy1XP2WI 9:17:48 and 7:40:03): a salmon-orange crystal capsule
     *  in a dark charcoal wall bracket. Hangs on a wall face like a wall torch. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWallMountBlock> LABYRINTH_CAPSULE_LAMP = BLOCKS.registerBlock("labyrinth_capsule_lamp",
            p -> new com.pryuan.mcslime.block.LabyrinthWallMountBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0F, 3.0F)
                    .sound(SoundType.LANTERN).lightLevel(s -> 15).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED),
                    net.minecraft.world.phys.shapes.Shapes.or(Block.box(4, 1, 10, 12, 3, 16), Block.box(4, 3, 11, 12, 15, 16))));
    /** Labyrinth warp pad: a glowing floor ring linking the labyrinth's sub-zones. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWarpPadBlock> LABYRINTH_WARP_PAD = BLOCKS.registerBlock("labyrinth_warp_pad",
            p -> new com.pryuan.mcslime.block.LabyrinthWarpPadBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.AMETHYST)));
    /** The door of light filling a warp portal's brick gate (#91 round 5): no collision, one piece of the door per block. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWarpLightBlock> LABYRINTH_WARP_LIGHT = BLOCKS.registerBlock("labyrinth_warp_light",
            p -> new com.pryuan.mcslime.block.LabyrinthWarpLightBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.AMETHYST).noCollision().noOcclusion().isSuffocating((st, l, ps) -> false).isViewBlocking((st, l, ps, box) -> false)));

    /** Waterworks lilac moss: the pool edges and cave floor patches in the zone's violet instead of green (#91 round 3). */
    /** Labyrinth waterworks hanging kelp (SR2 7:41:09, 7:48:13): green blades trailing from ledges, out of water. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthHangingKelpBlock> LABYRINTH_HANGING_KELP = BLOCKS.registerBlock("labyrinth_hanging_kelp",
            p -> new com.pryuan.mcslime.block.LabyrinthHangingKelpBlock(p.mapColor(MapColor.COLOR_GREEN).noCollision().instabreak()
                    .sound(SoundType.WET_GRASS).noOcclusion().replaceable().ignitedByLava()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<Block> LABYRINTH_LILAC_MOSS = BLOCKS.registerSimpleBlock("labyrinth_lilac_moss",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS));
    public static final DeferredBlock<net.minecraft.world.level.block.CarpetBlock> LABYRINTH_LILAC_MOSS_CARPET = BLOCKS.registerBlock("labyrinth_lilac_moss_carpet",
            p -> new net.minecraft.world.level.block.CarpetBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS_CARPET)));
    /** Impossible Sky teal moss for the path edges, SR2's teal-blue grass (地形 #94 L6). */
    public static final DeferredBlock<Block> LABYRINTH_TEAL_MOSS = BLOCKS.registerSimpleBlock("labyrinth_teal_moss",
            p -> p.mapColor(MapColor.WARPED_NYLIUM).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS));
    public static final DeferredBlock<net.minecraft.world.level.block.CarpetBlock> LABYRINTH_TEAL_MOSS_CARPET = BLOCKS.registerBlock("labyrinth_teal_moss_carpet",
            p -> new net.minecraft.world.level.block.CarpetBlock(p.mapColor(MapColor.WARPED_NYLIUM).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS_CARPET)));
    /** Terrarium and Prisma Core moss (SR2 #369798 / #256258): cool teal-green with sunlit emerald sprouts, on a 64 px sheet. */
    public static final DeferredBlock<Block> LABYRINTH_TERRARIUM_MOSS = BLOCKS.registerSimpleBlock("labyrinth_terrarium_moss",
            p -> p.mapColor(MapColor.COLOR_GREEN).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS));
    /** Labyrinth waterworks swirl medallion (SR2 7:41:05, 7:41:09): a verdigris relief disc hung on a wall. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWallMountBlock> LABYRINTH_SWIRL_MEDALLION = BLOCKS.registerBlock("labyrinth_swirl_medallion",
            p -> new com.pryuan.mcslime.block.LabyrinthWallMountBlock(p.mapColor(MapColor.WARPED_STEM).strength(1.5F, 6.0F)
                    .sound(SoundType.COPPER).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED),
                    Block.box(1, 1, 13, 15, 15, 16)));
    public static final DeferredBlock<net.minecraft.world.level.block.CarpetBlock> LABYRINTH_TERRARIUM_MOSS_CARPET = BLOCKS.registerBlock("labyrinth_terrarium_moss_carpet",
            p -> new net.minecraft.world.level.block.CarpetBlock(p.mapColor(MapColor.COLOR_GREEN).strength(-1.0F, 3600000.0F).sound(SoundType.MOSS_CARPET)));
    /** Cobalt grass ground (SR2 #479BE6 family) and the blue leaves of its trees. */
    public static final DeferredBlock<Block> LABYRINTH_COBALT_GRASS = BLOCKS.registerSimpleBlock("labyrinth_cobalt_grass",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> LABYRINTH_COBALT_LEAVES = BLOCKS.registerBlock("labyrinth_cobalt_leaves",
            p -> new com.pryuan.mcslime.block.TreeLeavesBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GRASS).noOcclusion()));
    /** Lava Depths ruby grass (SR2 #D54B4D family): dark-red spiky tufts in the cracks, two shapes. */
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberTealTuftBlock> LABYRINTH_RUBY_GRASS = BLOCKS.registerBlock("labyrinth_ruby_grass",
            p -> new com.pryuan.mcslime.block.EmberTealTuftBlock(p.mapColor(MapColor.COLOR_RED).replaceable().noCollision().instabreak()
                    .sound(SoundType.GRASS).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    /** Lava zone's ember fungus (round 2): a cross-sprite mushroom between crimson fungus and the ember palette; replaces vanilla crimson fungus there. */
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberTealTuftBlock> LABYRINTH_EMBER_FUNGUS = BLOCKS.registerBlock("labyrinth_ember_fungus",
            p -> new com.pryuan.mcslime.block.EmberTealTuftBlock(p.mapColor(MapColor.COLOR_RED).replaceable().noCollision().instabreak()
                    .sound(SoundType.FUNGUS).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    /** Lava zone's lava plant (L1, user: 改成多用模組內的方塊): the lava-plant pot's flame frond as a cross plant on its own,
     *  the brightest plant in the Lava Depths' clumps. */
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberTealTuftBlock> LABYRINTH_LAVA_PLANT = BLOCKS.registerBlock("labyrinth_lava_plant",
            p -> new com.pryuan.mcslime.block.EmberTealTuftBlock(p.mapColor(MapColor.COLOR_ORANGE).replaceable().noCollision().instabreak()
                    .sound(SoundType.GRASS).lightLevel(s -> 10).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));

    // --- L6: the Impossible Sky's wheel window, which is the door the deck chain's beam puzzle opens
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWheelDoorBlock> LABYRINTH_WHEEL_DOOR =
            BLOCKS.registerBlock("labyrinth_wheel_door", com.pryuan.mcslime.block.LabyrinthWheelDoorBlock::new);

    // --- L6: the Strand court's barred doors and windows, a still cell of the Sky Shadow doors' bronze grille
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBronzeGrilleBlock> LABYRINTH_BRONZE_GRILLE =
            BLOCKS.registerBlock("labyrinth_bronze_grille", com.pryuan.mcslime.block.LabyrinthBronzeGrilleBlock::new);

    // --- 光影 session: SR2's Grey Labyrinth Portal, a player-built one-way teleporter to the Impossible Sky
    public static final DeferredBlock<com.pryuan.mcslime.block.GreyLabyrinthPortalBlock> GREY_LABYRINTH_PORTAL =
            BLOCKS.registerBlock("grey_labyrinth_portal", com.pryuan.mcslime.block.GreyLabyrinthPortalBlock::new);

    // --- chicken nests + wild tilled soil (2026-12-18): every wild flock has a nest; about half the wild veggie patches are tilled
    public static final DeferredBlock<com.pryuan.mcslime.block.ChickenNestBlock> CHICKEN_NEST = BLOCKS.registerBlock("chicken_nest",
            p -> new com.pryuan.mcslime.block.ChickenNestBlock(p.mapColor(MapColor.COLOR_YELLOW).strength(0.5F)
                    .sound(SoundType.GRASS).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<com.pryuan.mcslime.block.WildTilledSoilBlock> WILD_TILLED_SOIL = BLOCKS.registerBlock("wild_tilled_soil",
            p -> new com.pryuan.mcslime.block.WildTilledSoilBlock(p.mapColor(MapColor.DIRT).strength(0.6F).sound(SoundType.GRAVEL)));

    /** Grey Labyrinth handwheel valve (SR2 labyPipeDecoValve_01) on the Waterworks' and Lava Depths' pipes and walls: a brass
     *  drum and dome; its block entity's renderer turns the three-spoke wheel (8 s a turn, our speed: SR2's does not turn). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeValveBlock> LABYRINTH_PIPE_VALVE = BLOCKS.registerBlock("labyrinth_pipe_valve",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeValveBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));

    /** Grey Labyrinth water gate (SR2 labyWater_gate01): the anchor of the carved brass and glass gate whose two pieces part and close. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWaterGateBlock> LABYRINTH_WATER_GATE = BLOCKS.registerBlock("labyrinth_water_gate",
            p -> new com.pryuan.mcslime.block.LabyrinthWaterGateBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noCollision(), false));
    /** Our round water gate (not in SR2): the anchor of the carved brass and glass disc that turns once in 40 s. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWaterGateBlock> LABYRINTH_WATER_DISC = BLOCKS.registerBlock("labyrinth_water_disc",
            p -> new com.pryuan.mcslime.block.LabyrinthWaterGateBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noCollision(), true));

    // --- textures/models 2026-12-21: Tower B's moon ring (SR2 labyWater_platformMoon_01 on its pedestal), at 70 % since 2026-12-23, four blocks
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthMoonRingBlock> LABYRINTH_MOON_RING = BLOCKS.registerBlock("labyrinth_moon_ring",
            p -> new com.pryuan.mcslime.block.LabyrinthMoonRingBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));

    // --- textures/models 2026-12-21: Tower B's wall copper gear ring (SR2 labyPillar_Center01 + labyWater_platformMoon_01 (1)), seven blocks
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWallGearRingBlock> LABYRINTH_WALL_GEAR_RING = BLOCKS.registerBlock("labyrinth_wall_gear_ring",
            p -> new com.pryuan.mcslime.block.LabyrinthWallGearRingBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion()));
    // --- sky copper grate 2026-12-21: cutout ornamental copper lattice replacing vanilla exposed_copper_grate
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCopperGrateBlock> LABYRINTH_SKY_COPPER_GRATE =
            BLOCKS.registerBlock("labyrinth_sky_copper_grate", com.pryuan.mcslime.block.LabyrinthCopperGrateBlock::new);

    // --- round-pipes-3d 2026-12-21: Grey Labyrinth true 3D round pipes (1x1 thin, 3x3 med & 5x5 hollow large)
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeThinBlock> LABYRINTH_PIPE_THIN = BLOCKS.registerBlock("labyrinth_pipe_thin",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeThinBlock(p.mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeMedBlock> LABYRINTH_PIPE_MED = BLOCKS.registerBlock("labyrinth_pipe_med",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeMedBlock(p.mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeLargeBlock> LABYRINTH_PIPE_LARGE = BLOCKS.registerBlock("labyrinth_pipe_large",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeLargeBlock(p.mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion()));

    // --- sky buildings 2026-12-22: the labyrinth's round stone pillars (SR2 labyrinthPillar02 / labyrinthPillar01C), 3 x 3 blocks across
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundPillarBlock> LABYRINTH_PILLAR_TAPERED = BLOCKS.registerBlock("labyrinth_pillar_tapered",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundPillarBlock.Tapered(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundPillarBlock> LABYRINTH_PILLAR_RINGED = BLOCKS.registerBlock("labyrinth_pillar_ringed",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundPillarBlock.Ringed(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));
    // the same two for the buildings at 70%
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundPillarBlock> LABYRINTH_PILLAR_TAPERED_SMALL = BLOCKS.registerBlock("labyrinth_pillar_tapered_small",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundPillarBlock.TaperedSmall(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundPillarBlock> LABYRINTH_PILLAR_RINGED_SMALL = BLOCKS.registerBlock("labyrinth_pillar_ringed_small",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundPillarBlock.RingedSmall(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion()));
    // the carved stone slimes that take no plort (SR2 ruinSlimeStatue01..06), decor only
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_LAUGHING = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.LAUGHING);
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_SMILING = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.SMILING);
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_SLEEPING = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.SLEEPING);
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_STARTLED = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.STARTLED);
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_SHATTERED = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.SHATTERED);
    public static final DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> RUIN_SLIME_STATUE_CRACKED = ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face.CRACKED);

    private static DeferredBlock<com.pryuan.mcslime.block.RuinSlimeStatueBlock> ruinStatue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face face) {
        return BLOCKS.registerBlock(face.id(), p -> new com.pryuan.mcslime.block.RuinSlimeStatueBlock(p.mapColor(MapColor.TERRACOTTA_PURPLE)
                .strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion(), face));
    }

    /** The labyrinth's own geyser (SR2 mesh_labyGeyser01), 5 x 5 blocks: a stone collar round a wave-patterned metal grate. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthGeyserBlock> LABYRINTH_GEYSER =
            BLOCKS.registerBlock("labyrinth_geyser", com.pryuan.mcslime.block.LabyrinthGeyserBlock::new);

    /** The round arches of the two sky bridges, one piece a cell; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBridgeArchBlock> LABYRINTH_BRIDGE_ARCH = BLOCKS.registerBlock("labyrinth_bridge_arch",
            p -> new com.pryuan.mcslime.block.LabyrinthBridgeArchBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion().noLootTable()));

    /** The solid, unseen cells round the centre of a round water gate placed by hand. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWaterDiscPartBlock> LABYRINTH_WATER_DISC_PART = BLOCKS.registerBlock("labyrinth_water_disc_part",
            p -> new com.pryuan.mcslime.block.LabyrinthWaterDiscPartBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    // --- sky buildings 2026-12-23: the bends and fittings of the 3-wide round pipe, small clay pots and the planter that joins up
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_ELBOW = BLOCKS.registerBlock("labyrinth_pipe_med_elbow",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Elbow(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_S_LONG = BLOCKS.registerBlock("labyrinth_pipe_med_s_long",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.SLong(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_S_SHORT = BLOCKS.registerBlock("labyrinth_pipe_med_s_short",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.SShort(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_ELBOW45 = BLOCKS.registerBlock("labyrinth_pipe_med_elbow45",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Elbow45(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_SLANT = BLOCKS.registerBlock("labyrinth_pipe_med_slant",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Slant(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_END_CAP = BLOCKS.registerBlock("labyrinth_pipe_med_end_cap",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.EndCap(pipeKit(p, MapColor.COLOR_ORANGE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_ROUND_GRATE = BLOCKS.registerBlock("labyrinth_pipe_med_round_grate",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.RoundGrate(pipeKit(p, MapColor.COLOR_ORANGE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_WALL_SEAT = BLOCKS.registerBlock("labyrinth_pipe_med_wall_seat",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.WallSeat(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_ROUND_SUPPORT = BLOCKS.registerBlock("labyrinth_pipe_med_round_support",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.RoundSupport(pipeKit(p, MapColor.COLOR_GRAY)));
    // 2026-12-25: what the round pipes still lacked: T joint, window and torn end (3 wide), bend and T (5 wide), bend (1 wide)
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_TEE = BLOCKS.registerBlock("labyrinth_pipe_med_tee",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Tee(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_WINDOW = BLOCKS.registerBlock("labyrinth_pipe_med_window",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Window(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_MED_BURST = BLOCKS.registerBlock("labyrinth_pipe_med_burst",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Burst(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_LARGE_ELBOW = BLOCKS.registerBlock("labyrinth_pipe_large_elbow",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.LargeElbow(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeKitBlock> LABYRINTH_PIPE_LARGE_TEE = BLOCKS.registerBlock("labyrinth_pipe_large_tee",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.LargeTee(pipeKit(p, MapColor.COLOR_GRAY)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock> LABYRINTH_PIPE_THIN_ELBOW = BLOCKS.registerBlock("labyrinth_pipe_thin_elbow",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock(pipeKit(p, MapColor.COLOR_GRAY)));

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties pipeKit(net.minecraft.world.level.block.state.BlockBehaviour.Properties p, MapColor color) {
        return p.mapColor(color).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noLootTable()
                .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE);
    }

    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPotBlock> LABYRINTH_POT_LOW = BLOCKS.registerBlock("labyrinth_pot_low",
            p -> new com.pryuan.mcslime.block.LabyrinthPotBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.DECORATED_POT).noOcclusion().noLootTable(), 12));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPotBlock> LABYRINTH_POT_ROUND = BLOCKS.registerBlock("labyrinth_pot_round",
            p -> new com.pryuan.mcslime.block.LabyrinthPotBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.DECORATED_POT).noOcclusion().noLootTable(), 16));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPotBlock> LABYRINTH_POT_TALL = BLOCKS.registerBlock("labyrinth_pot_tall",
            p -> new com.pryuan.mcslime.block.LabyrinthPotBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.DECORATED_POT).noOcclusion().noLootTable(), 20));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlanterBlock> LABYRINTH_PLANTER = BLOCKS.registerBlock("labyrinth_planter",
            p -> new com.pryuan.mcslime.block.LabyrinthPlanterBlock(p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion().noLootTable()));

    /** The labyrinth geyser at 3 cells wide, for the buildings at 70 % (user 2026-12-23). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthGeyserSmallBlock> LABYRINTH_GEYSER_SMALL =
            BLOCKS.registerBlock("labyrinth_geyser_small", com.pryuan.mcslime.block.LabyrinthGeyserSmallBlock::new);

    /** The copper band at half height, for low rims (user 2026-12-23). */
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_SKY_COPPER_BAND_SLAB = BLOCKS.registerBlock("labyrinth_sky_copper_band_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)));

    /** SR2's barred copper gate, 4 x 4: sinks into the floor when a switch near it is pressed (user 2026-12-23). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCopperGateBlock> LABYRINTH_COPPER_GATE = BLOCKS.registerBlock("labyrinth_copper_gate",
            p -> new com.pryuan.mcslime.block.LabyrinthCopperGateBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    // --- sky lamps 2026-12-23: SR2's lamps for the sky buildings (labyLamp02-04, labyLampWall01/03, labyLampHanging01/02), the chain they
    // hang from, and stone pieces that go from square to round
    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> skyLamp(String name, com.pryuan.mcslime.block.LabyrinthLampBlock.Kind kind) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthLampBlock(kind, p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                .sound(SoundType.LANTERN).noOcclusion()));
    }

    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_ARCH_LAMP = skyLamp("labyrinth_arch_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.ARCH);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_NICHE_LAMP = skyLamp("labyrinth_niche_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.NICHE);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_WALL_LAMP = skyLamp("labyrinth_wall_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.WALL);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_STAFF_LAMP = skyLamp("labyrinth_staff_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.STAFFS);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_STAFF_LAMP_SINGLE = skyLamp("labyrinth_staff_lamp_single", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.STAFF);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_HANGING_LAMP = skyLamp("labyrinth_hanging_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.HANGING);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_RING_LAMP = skyLamp("labyrinth_ring_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.RING);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampBlock> LABYRINTH_CEILING_LAMP = skyLamp("labyrinth_ceiling_lamp", com.pryuan.mcslime.block.LabyrinthLampBlock.Kind.CEILING);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampChainBlock> LABYRINTH_LAMP_CHAIN = BLOCKS.registerBlock("labyrinth_lamp_chain",
            p -> new com.pryuan.mcslime.block.LabyrinthLampChainBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.CHAIN).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthArchCornerBlock> LABYRINTH_SKY_ARCH_CORNER = BLOCKS.registerBlock("labyrinth_sky_arch_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthArchCornerBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthArchPostBlock> LABYRINTH_SKY_ARCH_POST = BLOCKS.registerBlock("labyrinth_sky_arch_post",
            p -> new com.pryuan.mcslime.block.LabyrinthArchPostBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_ROUND_CORNER = BLOCKS.registerBlock("labyrinth_sky_round_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(1, 16, p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER = BLOCKS.registerBlock("labyrinth_sky_copper_band_round_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(1, 16, p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The Terrarium's old gold-bronze: rims rubbed bright round a dark middle; the same tones as LABYRINTH_COPPER_TRIM. */
    public static final DeferredBlock<Block> LABYRINTH_TERRARIUM_BRONZE_BAND = BLOCKS.registerSimpleBlock("labyrinth_terrarium_bronze_band",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_TERRARIUM_BRONZE_BAND_ROUND_CORNER = BLOCKS.registerBlock("labyrinth_terrarium_bronze_band_round_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(1, 16, p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER_SLAB = BLOCKS.registerBlock("labyrinth_sky_copper_band_round_corner_slab",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(1, 8, p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_WIDE_ROUND_CORNER = BLOCKS.registerBlock("labyrinth_sky_wide_round_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(2, 16, p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER = BLOCKS.registerBlock("labyrinth_sky_copper_band_wide_round_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(2, 16, p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_SLAB = BLOCKS.registerBlock("labyrinth_sky_copper_band_wide_round_corner_slab",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(2, 8, p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion()));
    /** The coping on a round parapet, between {@link #LABYRINTH_SKY_SMOOTH_SLAB}s. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundCornerBlock> LABYRINTH_SKY_ROUND_CORNER_SLAB = BLOCKS.registerBlock("labyrinth_sky_round_corner_slab",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundCornerBlock(1, 8, p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    /** A quarter of a round arch 3 blocks in radius, in the pale brick's own stone: two over a doorway 6 blocks wide. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWideArchCornerBlock> LABYRINTH_PALE_WIDE_ARCH_CORNER = BLOCKS.registerBlock("labyrinth_pale_wide_arch_corner",
            p -> new com.pryuan.mcslime.block.LabyrinthWideArchCornerBlock(p.mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.CALCITE).noOcclusion()));
    // --- sky decorations 2026-12-23: SR2's ivy, plants, violet rocks, worn stone edges and copper pendants of the sky buildings
    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthIvyBlock> skyIvy(String name, MapColor colour) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthIvyBlock(p.mapColor(colour).noCollision().instabreak().replaceable().noOcclusion().sound(SoundType.VINE)
                .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    }

    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> skyPlant(String name, MapColor colour, double width, double height) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthPlantBlock(width, height, p.mapColor(colour).noCollision().instabreak().replaceable().noOcclusion().sound(SoundType.GRASS)
                .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ).pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    }

    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> skyPendant(String name) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthPendantBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.CHAIN).noOcclusion()));
    }

    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthIvyBlock> LABYRINTH_IVY = skyIvy("labyrinth_ivy", MapColor.COLOR_GREEN);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthIvyBlock> LABYRINTH_CRIMSON_IVY = skyIvy("labyrinth_crimson_ivy", MapColor.COLOR_RED);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthIvyBlock> LABYRINTH_BLUE_IVY = skyIvy("labyrinth_blue_ivy", MapColor.COLOR_BLUE);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_BROAD_GRASS = skyPlant("labyrinth_broad_grass", MapColor.PLANT, 12, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_CRIMSON_BROAD_GRASS = skyPlant("labyrinth_crimson_broad_grass", MapColor.COLOR_RED, 12, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_ROSETTE_FLOWER = skyPlant("labyrinth_rosette_flower", MapColor.COLOR_PINK, 14, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_BUD_GRASS = skyPlant("labyrinth_bud_grass", MapColor.PLANT, 12, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_PLUME_GRASS = skyPlant("labyrinth_plume_grass", MapColor.COLOR_PURPLE, 14, 16);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_BELL_FLOWER = skyPlant("labyrinth_bell_flower", MapColor.COLOR_PINK, 10, 15);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_VIOLET_GRASS = skyPlant("labyrinth_violet_grass", MapColor.COLOR_PURPLE, 14, 10);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_AMBER_POPPY = skyPlant("labyrinth_amber_poppy", MapColor.COLOR_YELLOW, 12, 12);
    public static final DeferredBlock<Block> LABYRINTH_VIOLET_ROCK = BLOCKS.registerBlock("labyrinth_violet_rock",
            p -> new Block(p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> LABYRINTH_VIOLET_ROCK_STAIRS = BLOCKS.registerBlock("labyrinth_violet_rock_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(LABYRINTH_VIOLET_ROCK.get().defaultBlockState(), p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> LABYRINTH_VIOLET_ROCK_SLAB = BLOCKS.registerBlock("labyrinth_violet_rock_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBoulderBlock> LABYRINTH_VIOLET_BOULDER = BLOCKS.registerBlock("labyrinth_violet_boulder",
            p -> new com.pryuan.mcslime.block.LabyrinthBoulderBlock(com.pryuan.mcslime.block.LabyrinthBoulderBlock.Kind.ROUND, p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBoulderBlock> LABYRINTH_VIOLET_BOULDER_TALL = BLOCKS.registerBlock("labyrinth_violet_boulder_tall",
            p -> new com.pryuan.mcslime.block.LabyrinthBoulderBlock(com.pryuan.mcslime.block.LabyrinthBoulderBlock.Kind.TALL, p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBoulderBlock> LABYRINTH_VIOLET_BOULDER_WIDE = BLOCKS.registerBlock("labyrinth_violet_boulder_wide",
            p -> new com.pryuan.mcslime.block.LabyrinthBoulderBlock(com.pryuan.mcslime.block.LabyrinthBoulderBlock.Kind.WIDE, p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBoulderBlock> LABYRINTH_VIOLET_BOULDER_GROUP = BLOCKS.registerBlock("labyrinth_violet_boulder_group",
            p -> new com.pryuan.mcslime.block.LabyrinthBoulderBlock(com.pryuan.mcslime.block.LabyrinthBoulderBlock.Kind.GROUP, p.mapColor(MapColor.TERRACOTTA_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPlantBlock> LABYRINTH_VIOLET_PEBBLES = BLOCKS.registerBlock("labyrinth_violet_pebbles",
            p -> new com.pryuan.mcslime.block.LabyrinthPlantBlock(14, 4, p.mapColor(MapColor.TERRACOTTA_BLUE).noCollision().instabreak().replaceable().noOcclusion().sound(SoundType.STONE)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthSkyEdgeBlock> LABYRINTH_SKY_EDGE = BLOCKS.registerBlock("labyrinth_sky_edge",
            p -> new com.pryuan.mcslime.block.LabyrinthSkyEdgeBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLampChainBlock> LABYRINTH_COPPER_CHAIN = BLOCKS.registerBlock("labyrinth_copper_chain",
            p -> new com.pryuan.mcslime.block.LabyrinthLampChainBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.CHAIN).noOcclusion()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> LABYRINTH_COPPER_PENDANT_PLATE = skyPendant("labyrinth_copper_pendant_plate");
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> LABYRINTH_COPPER_PENDANT_KEYHOLE = skyPendant("labyrinth_copper_pendant_keyhole");
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> LABYRINTH_COPPER_PENDANT_RING = skyPendant("labyrinth_copper_pendant_ring");
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> LABYRINTH_COPPER_PENDANT_FLOWER = skyPendant("labyrinth_copper_pendant_flower");
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPendantBlock> LABYRINTH_COPPER_PENDANT_LOOP = skyPendant("labyrinth_copper_pendant_loop");

    /** An unseen spot one of the Labyrinth's running sounds comes from, where no block of its own stands for the thing (no item: builders place it). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthSoundBlock> LABYRINTH_SOUND = BLOCKS.registerBlock("labyrinth_sound",
            p -> new com.pryuan.mcslime.block.LabyrinthSoundBlock(p.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** SR2's round floor button, 4 x 4 and 2 high: opens the copper gates near it (user 2026-12-23: 「塔Ａ下面用的應該是圓按鈕」). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthFloorButtonBlock> LABYRINTH_FLOOR_BUTTON = BLOCKS.registerBlock("labyrinth_floor_button",
            p -> new com.pryuan.mcslime.block.LabyrinthFloorButtonBlock(p.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                    .noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthFloorButtonBlock::light)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** SR2's great bell of a Labyrinth region, 3 x 3 and 6 high: this is its lowest middle cell, the part its others. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBigBellBlock> LABYRINTH_BIG_BELL = BLOCKS.registerBlock("labyrinth_big_bell",
            p -> new com.pryuan.mcslime.block.LabyrinthBigBellBlock(p.mapColor(MapColor.TERRACOTTA_BROWN).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().lightLevel(s -> s.getValue(com.pryuan.mcslime.block.LabyrinthBigBellBlock.ACTIVE) ? 12 : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBigBellPartBlock> LABYRINTH_BIG_BELL_PART = BLOCKS.registerBlock("labyrinth_big_bell_part",
            p -> new com.pryuan.mcslime.block.LabyrinthBigBellPartBlock(p.mapColor(MapColor.TERRACOTTA_BROWN).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    /** Whether a region's bell has been rung: the lamp on the way to its bell room, and the end of its pipe on the wall of the Prisma Core's hall. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBellLampBlock> LABYRINTH_BELL_LAMP = BLOCKS.registerBlock("labyrinth_bell_lamp",
            p -> new com.pryuan.mcslime.block.LabyrinthBellLampBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.AMETHYST)
                    .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthPipeLightBlock> LABYRINTH_PIPE_LIGHT = BLOCKS.registerBlock("labyrinth_pipe_light",
            p -> new com.pryuan.mcslime.block.LabyrinthPipeLightBlock(p.mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    // 餘燼山谷迷宮入口（SR2 zoneGorgeGateTransfer 的 70%）：隧道的大圓拱、浮空歪石、焦黑枯樹、鐘乳石尖
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthLilacArchBlock> LABYRINTH_LILAC_ARCH = BLOCKS.registerBlock("labyrinth_lilac_arch",
            p -> new com.pryuan.mcslime.block.LabyrinthLilacArchBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWineRingBlock> LABYRINTH_WINE_RING = BLOCKS.registerBlock("labyrinth_wine_ring",
            p -> new com.pryuan.mcslime.block.LabyrinthWineRingBlock(p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthFloatingStoneBlock> LABYRINTH_FLOATING_STONE = BLOCKS.registerBlock("labyrinth_floating_stone",
            p -> new com.pryuan.mcslime.block.LabyrinthFloatingStoneBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberDeadTreeBlock> EMBER_DEAD_TREE = BLOCKS.registerBlock("ember_dead_tree",
            p -> new com.pryuan.mcslime.block.EmberDeadTreeBlock(p.mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberRedVineBlock> EMBER_RED_VINE = BLOCKS.registerBlock("ember_red_vine",
            p -> new com.pryuan.mcslime.block.EmberRedVineBlock(p.mapColor(MapColor.COLOR_RED).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.EmberStalactiteBlock> EMBER_STALACTITE = BLOCKS.registerBlock("ember_stalactite",
            p -> new com.pryuan.mcslime.block.EmberStalactiteBlock(p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));
    // 星光海岸迷宮入口（SR2 zoneStrandLabyrinthGate 的 70%）：大白拱的圓邊、鐘形大菇叢、平頂大菇、傘樹、粗根
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandArchBlock> STRAND_ARCH = BLOCKS.registerBlock("strand_arch",
            p -> new com.pryuan.mcslime.block.StrandArchBlock(p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandGrowthBlock> STRAND_BELL_SHROOMS = BLOCKS.registerBlock("strand_bell_shrooms",
            p -> new com.pryuan.mcslime.block.StrandGrowthBlock(com.pryuan.mcslime.block.StrandGrowthBlock.Kind.BELL, p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.FUNGUS).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandGrowthBlock> STRAND_SHELF_SHROOM = BLOCKS.registerBlock("strand_shelf_shroom",
            p -> new com.pryuan.mcslime.block.StrandGrowthBlock(com.pryuan.mcslime.block.StrandGrowthBlock.Kind.SHELF, p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.FUNGUS).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandGrowthBlock> STRAND_TREE = BLOCKS.registerBlock("strand_tree",
            p -> new com.pryuan.mcslime.block.StrandGrowthBlock(com.pryuan.mcslime.block.StrandGrowthBlock.Kind.TREE, p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandGrowthBlock> STRAND_ROOTS = BLOCKS.registerBlock("strand_roots",
            p -> new com.pryuan.mcslime.block.StrandGrowthBlock(com.pryuan.mcslime.block.StrandGrowthBlock.Kind.ROOTS, p.mapColor(MapColor.COLOR_BROWN).strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()));
    public static final DeferredBlock<com.pryuan.mcslime.block.StrandBeamDoorBlock> STRAND_BEAM_DOOR = BLOCKS.registerBlock("strand_beam_door",
            p -> new com.pryuan.mcslime.block.StrandBeamDoorBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable()));

    // the wood of the four zones' outdoor trees: round trunks a block, half a block or a fence post wide, cut block by block; no items of their own
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> RF_BONSAI_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.RF_BONSAI, RF_BONSAI_LOG, MapColor.TERRACOTTA_PINK, SoundType.CHERRY_WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> EV_CHARWOOD_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.EV_CHARWOOD, EV_CHARWOOD_LOG, MapColor.COLOR_BLACK, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> SS_UMBRELLA_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_UMBRELLA, SS_PUFFBALL_LOG, MapColor.COLOR_LIGHT_GRAY, SoundType.CHERRY_WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> CRIMSON_SPRUCE_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.CRIMSON_SPRUCE, CRIMSON_SPRUCE_LOG, MapColor.TERRACOTTA_PURPLE, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> RF_CYPRESS_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.RF_CYPRESS, RF_CYPRESS_LOG, MapColor.TERRACOTTA_BROWN, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> EV_AMBER_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.EV_AMBER, EV_AMBER_LOG, MapColor.TERRACOTTA_ORANGE, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> EV_PALM_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.EV_PALM, EV_PALM_LOG, MapColor.TERRACOTTA_YELLOW, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> MAGMA_PALM_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.MAGMA_PALM, MAGMA_PALM_LOG, MapColor.TERRACOTTA_BLUE, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> REDWOOD_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.REDWOOD, REDWOOD_LOG, MapColor.TERRACOTTA_RED, SoundType.WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> AURORA_PINE_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.AURORA_PINE, AURORA_PINE_LOG, MapColor.COLOR_CYAN, SoundType.WOOD);

    // the strand's big ones: the great tree, the Midday trees on the dividing line, the mangroves of the marsh
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> SS_GREAT_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_GREAT, SS_MANGROVE_WOOD, MapColor.TERRACOTTA_ORANGE, SoundType.CHERRY_WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> SS_MIDDAY_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_MIDDAY, SS_MANGROVE_WOOD, MapColor.TERRACOTTA_PINK, SoundType.CHERRY_WOOD);
    public static final DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> SS_MANGROVE_TREE = outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.SS_MANGROVE, SS_MANGROVE_WOOD, MapColor.TERRACOTTA_PINK, SoundType.CHERRY_WOOD);

    private static DeferredBlock<com.pryuan.mcslime.block.OutdoorTreeBlock> outdoorTree(com.pryuan.mcslime.world.terrain.TreeShapes.Kind kind, DeferredBlock<? extends Block> log, MapColor color, SoundType sound) {
        return BLOCKS.registerBlock(kind.id, p -> com.pryuan.mcslime.block.OutdoorTreeBlock.of(kind, log,
                kind == com.pryuan.mcslime.world.terrain.TreeShapes.Kind.EV_PALM ? EV_PALM_LEAVES : MAGMA_PALM_LEAVES, p.mapColor(color).strength(2.0F).sound(sound).noOcclusion()));
    }

    private static final DeferredBlock<?>[] OUTDOOR_TREES = {RF_BONSAI_TREE, EV_CHARWOOD_TREE, SS_UMBRELLA_TREE, CRIMSON_SPRUCE_TREE,
            RF_CYPRESS_TREE, EV_AMBER_TREE, EV_PALM_TREE, MAGMA_PALM_TREE, REDWOOD_TREE, AURORA_PINE_TREE, SS_GREAT_TREE, SS_MIDDAY_TREE, SS_MANGROVE_TREE};   // in the order of TreeShapes.Kind

    /** The block a terrain sculpt's tree wood stands for ({@code Sculpt.tree}). */
    public static net.minecraft.world.level.block.state.BlockState outdoorTree(int code) {
        return ((com.pryuan.mcslime.block.OutdoorTreeBlock) OUTDOOR_TREES[com.pryuan.mcslime.world.terrain.TreeShapes.kind(code).ordinal()].get()).state(code);
    }

    /** The round tubes, vaults and arches of the sky buildings, one piece a cell; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundLiningBlock> LABYRINTH_ROUND_LINING = BLOCKS.registerBlock("labyrinth_round_lining",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundLiningBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthRoundLiningBlock::light)));

    /** Where the round edge of a window runs through a wall: glass and stone cut along it; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundPaneBlock> LABYRINTH_ROUND_PANE = BLOCKS.registerBlock("labyrinth_round_pane",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundPaneBlock(p.mapColor(MapColor.GLOW_LICHEN).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((s, l, q, e) -> false).isRedstoneConductor((s, l, q) -> false)
                    .isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)));

    /** SR2's round door for a 5 x 5 hole in a wall two blocks thick: its leaf sinks when a button near it is pressed (user 2026-12-24: 「圓門可以」). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthRoundDoorBlock> LABYRINTH_ROUND_DOOR = BLOCKS.registerBlock("labyrinth_round_door",
            p -> new com.pryuan.mcslime.block.LabyrinthRoundDoorBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthRoundDoorBlock::light)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    // --- the last battle in the Prisma Core hall (mechanic/corefight); looks: docs/art_spec_v7/labyrinth/build_core_fight.py and client/render/CoreFightRenderer
    /** A Tarr growth that comes up in the first part. */
    public static final DeferredBlock<com.pryuan.mcslime.block.CoreTarrGrowthBlock> CORE_TARR_GROWTH = BLOCKS.registerBlock("core_tarr_growth",
            p -> new com.pryuan.mcslime.block.CoreTarrGrowthBlock(p.mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).sound(SoundType.SLIME_BLOCK)
                    .noLootTable().noOcclusion().isSuffocating((s, l, q) -> false).lightLevel(s -> s.getValue(com.pryuan.mcslime.block.CoreTarrGrowthBlock.PART) == com.pryuan.mcslime.block.CoreTarrGrowthBlock.MAIN ? 5 : 0).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** Plorts are shot into it in the second part. */
    public static final DeferredBlock<com.pryuan.mcslime.block.CorePlortIntakeBlock> CORE_PLORT_INTAKE = BLOCKS.registerBlock("core_plort_intake",
            p -> new com.pryuan.mcslime.block.CorePlortIntakeBlock(p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noLootTable().lightLevel(s -> s.getValue(com.pryuan.mcslime.block.CorePlortIntakeBlock.LIT) ? 12 : 0).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** Beside the intake; shows how many plorts are in. */
    public static final DeferredBlock<com.pryuan.mcslime.block.CorePlortGaugeBlock> CORE_PLORT_GAUGE = BLOCKS.registerBlock("core_plort_gauge",
            p -> new com.pryuan.mcslime.block.CorePlortGaugeBlock(p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS)
                    .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** The Vacpack fills its water tank there. */
    public static final DeferredBlock<com.pryuan.mcslime.block.CoreWaterStandBlock> CORE_WATER_STAND = BLOCKS.registerBlock("core_water_stand",
            p -> new com.pryuan.mcslime.block.CoreWaterStandBlock(p.mapColor(MapColor.WATER).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noLootTable().noOcclusion().lightLevel(s -> s.getValue(com.pryuan.mcslime.block.CoreWaterStandBlock.PART) == com.pryuan.mcslime.block.CoreWaterStandBlock.MAIN ? 8 : 0).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** Under the dome; its water opens the barrier, which is drawn from it too. */
    public static final DeferredBlock<com.pryuan.mcslime.block.CoreSprinklerBlock> CORE_SPRINKLER = BLOCKS.registerBlock("core_sprinkler",
            p -> new com.pryuan.mcslime.block.CoreSprinklerBlock(p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** Shuts the way out while the battle lasts. The prism curtain itself lets everyone through. */
    public static final DeferredBlock<Block> CORE_EXIT_SEAL = BLOCKS.registerSimpleBlock("core_exit_seal",
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.AMETHYST).noOcclusion().noLootTable().lightLevel(s -> 10)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));

    /** SR2's bronze trims of the Terrarium (labyTrim_*) and its askew windows' glass, one piece a cell; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCopperTrimBlock> LABYRINTH_COPPER_TRIM = BLOCKS.registerBlock("labyrinth_copper_trim",
            p -> new com.pryuan.mcslime.block.LabyrinthCopperTrimBlock(p.mapColor(MapColor.TERRACOTTA_PINK).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion().noLootTable()));

    /** The leaf of a water gate in the Waterworks' tower, which sinks into the floor; no item, the ways put it there (RisingRoute.Gate). Solid, or a bucket of water in this one cell would open the whole gate. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthTowerGateBlock> LABYRINTH_TOWER_GATE = BLOCKS.registerBlock("labyrinth_tower_gate",
            p -> new com.pryuan.mcslime.block.LabyrinthTowerGateBlock(p.mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().dynamicShape().forceSolidOn().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** SR2's solid bronze door in its stone arch, the way out of the switch room's well, for the same hole as the round door. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthBronzeDoorBlock> LABYRINTH_BRONZE_DOOR = BLOCKS.registerBlock("labyrinth_bronze_door",
            p -> new com.pryuan.mcslime.block.LabyrinthBronzeDoorBlock(p.mapColor(MapColor.TERRACOTTA_PURPLE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER)
                    .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** Tower D's round gem door for a 5 x 5 hole in a wall two blocks thick: opens when its three statues are fed (user 2026-12-24: 「都照 SR2 改」). */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlock> LABYRINTH_TOWER_GEM_DOOR = BLOCKS.registerBlock("labyrinth_tower_gem_door",
            p -> new com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlock(p.mapColor(MapColor.TERRACOTTA_LIGHT_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                    .noOcclusion().noLootTable().lightLevel(s -> 0).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    /** The gems over it, one for each statue. */
    public static final java.util.Map<com.pryuan.mcslime.block.LabyrinthTowerGemBlock.Kind, DeferredBlock<com.pryuan.mcslime.block.LabyrinthTowerGemBlock>> LABYRINTH_TOWER_GEMS =
            new java.util.EnumMap<>(com.pryuan.mcslime.block.LabyrinthTowerGemBlock.Kind.class);
    static {
        for (var kind : com.pryuan.mcslime.block.LabyrinthTowerGemBlock.Kind.values()) {
            LABYRINTH_TOWER_GEMS.put(kind, BLOCKS.registerBlock("labyrinth_tower_gem_" + kind.part(), p -> new com.pryuan.mcslime.block.LabyrinthTowerGemBlock(
                    p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noOcclusion().noLootTable()
                            .lightLevel(s -> s.getValue(com.pryuan.mcslime.block.LabyrinthTowerGemBlock.LIT) ? 7 : 0)
                            .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE), kind)));
        }
    }
    /** The great ring lying round an overworld story portal, one piece a cell; no item, the structures alone use it (user 2026-12-25). */
    public static final DeferredBlock<com.pryuan.mcslime.block.PortalRingBlock> PORTAL_RING = BLOCKS.registerBlock("portal_ring",
            p -> new com.pryuan.mcslime.block.PortalRingBlock(p.mapColor(MapColor.COLOR_ORANGE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                    .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    /** The rock of the long road's big crystals, six steps from the foot to the tip, each lighter than the one below (docs/art_spec_v7/labyrinth/paint_crystal_rock.py). */
    public static final java.util.List<DeferredBlock<Block>> LABYRINTH_CRYSTAL_ROCK =
            crystalRock(MapColor.COLOR_BLUE, MapColor.COLOR_BLUE, MapColor.TERRACOTTA_LIGHT_BLUE, MapColor.ICE, MapColor.ICE, MapColor.SNOW);

    private static java.util.List<DeferredBlock<Block>> crystalRock(MapColor... onMaps) {
        return java.util.stream.IntStream.range(0, onMaps.length).mapToObj(i -> BLOCKS.registerBlock("labyrinth_crystal_rock_" + (i + 1),
                p -> new Block(p.mapColor(onMaps[i]).strength(-1.0F, 3600000.0F).sound(SoundType.AMETHYST)))).toList();
    }

    /** The blue ice of the Terrarium's last halls: walls and tunnels; solid, not slippery, no glow (docs/art_spec_v7/labyrinth/paint_glacier_ice.py). */
    public static final DeferredBlock<Block> LABYRINTH_GLACIER_ICE = BLOCKS.registerSimpleBlock("labyrinth_glacier_ice",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS));
    /** The same ice darker: the outer walls and the top of the cave of the Terrarium's last two buildings. */
    public static final DeferredBlock<Block> LABYRINTH_DEEP_GLACIER_ICE = BLOCKS.registerSimpleBlock("labyrinth_deep_glacier_ice",
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS));

    /** The sloping tube, vaults, arches, bent glass and round beds of the Waterworks, one piece a cell; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthWaterworksLiningBlock> LABYRINTH_WATERWORKS_LINING = BLOCKS.registerBlock("labyrinth_waterworks_lining",
            p -> new com.pryuan.mcslime.block.LabyrinthWaterworksLiningBlock(p.mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE).noOcclusion().noLootTable().lightLevel(com.pryuan.mcslime.block.LabyrinthWaterworksLiningBlock::light)));
    /** The unseen, solid body round an overworld plort statue as big as SR2's; no item, the structures alone place it (user 2026-12-25). */
    public static final DeferredBlock<com.pryuan.mcslime.block.PlortStatuePartBlock> PLORT_STATUE_PART =
            BLOCKS.registerBlock("plort_statue_part", com.pryuan.mcslime.block.PlortStatuePartBlock::new);

    /** The Waterworks' thin streams of falling sand and water (SR2 Sand Stream, Waterfall_Thin_Long): looks only, nothing flows or collides. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthStreamBlock> LABYRINTH_SAND_STREAM = BLOCKS.registerBlock("labyrinth_sand_stream",
            p -> new com.pryuan.mcslime.block.LabyrinthStreamBlock(p.mapColor(MapColor.SAND).strength(-1.0F, 3600000.0F).sound(SoundType.SAND).noCollision().noOcclusion().noLootTable(), false));
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthStreamBlock> LABYRINTH_WATER_STREAM = BLOCKS.registerBlock("labyrinth_water_stream",
            p -> new com.pryuan.mcslime.block.LabyrinthStreamBlock(p.mapColor(MapColor.WATER).strength(-1.0F, 3600000.0F).sound(SoundType.SLIME_BLOCK).noCollision().noOcclusion().noLootTable(), true));

    private static DeferredBlock<com.pryuan.mcslime.block.WaterworksGateBlock> waterworksGate(String name, com.pryuan.mcslime.block.WaterworksGateBlock.Size size) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.WaterworksGateBlock(size, p.mapColor(MapColor.WARPED_NYLIUM).strength(-1.0F, 3600000.0F)
                .sound(SoundType.METAL).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));
    }

    /** The Waterworks' round-topped steel gates (SR2 DoorBlocker_B and labyDoorSimple_steel): they sink whole when a button near them is pressed (user 2026-12-25, sheet 63). */
    public static final DeferredBlock<com.pryuan.mcslime.block.WaterworksGateBlock> WATERWORKS_GATE = waterworksGate("waterworks_gate", com.pryuan.mcslime.block.WaterworksGateBlock.Size.GREAT);
    public static final DeferredBlock<com.pryuan.mcslime.block.WaterworksGateBlock> WATERWORKS_GATE_SMALL = waterworksGate("waterworks_gate_small", com.pryuan.mcslime.block.WaterworksGateBlock.Size.SMALL);

    /** The Waterworks' own stone and steel, large smooth blocks (SR2 envLabyrinthWallBrick01, envLabSteelTrim01; user 2026-12-25, sheet 63). Written by scripts/sr2/ww_stones.py. */
    public static final java.util.List<DeferredBlock<? extends Block>> WATERWORKS_STONES = waterworksStones();
    /** The sky area's grate in SR2's grey steel (envTechLabMetalTrim01): the gratings over the gutters of lower tunnel C. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCopperGrateBlock> WATERWORKS_GREY_STEEL_GRATE =
            BLOCKS.registerBlock("waterworks_grey_steel_grate", com.pryuan.mcslime.block.LabyrinthCopperGrateBlock::new);

    private static java.util.List<DeferredBlock<? extends Block>> waterworksStones() {
        java.util.List<DeferredBlock<? extends Block>> all = new java.util.ArrayList<>();
        java.util.Map<String, MapColor> kinds = new java.util.LinkedHashMap<>();
        kinds.put("pale", MapColor.QUARTZ);
        kinds.put("lilac", MapColor.COLOR_PURPLE);
        kinds.put("grey", MapColor.STONE);
        kinds.put("indigo", MapColor.TERRACOTTA_BLUE);
        kinds.put("dusk", MapColor.TERRACOTTA_LIGHT_BLUE);
        kinds.put("wine", MapColor.TERRACOTTA_MAGENTA);
        kinds.put("blush", MapColor.TERRACOTTA_WHITE);
        kinds.forEach((kind, color) -> {
            String name = "waterworks_" + kind + "_stone";
            java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockBehaviour.Properties> stone =
                    p -> p.mapColor(color).strength(-1.0F, 3600000.0F).sound(SoundType.STONE);
            DeferredBlock<Block> full = BLOCKS.registerSimpleBlock(name, stone);
            all.add(full);
            all.add(BLOCKS.registerBlock(name + "_stairs", p -> new net.minecraft.world.level.block.StairBlock(full.get().defaultBlockState(), stone.apply(p))));
            all.add(BLOCKS.registerBlock(name + "_slab", p -> new net.minecraft.world.level.block.SlabBlock(stone.apply(p))));
            all.add(BLOCKS.registerBlock(name + "_wall", p -> new net.minecraft.world.level.block.WallBlock(stone.apply(p).forceSolidOn())));
        });
        all.add(BLOCKS.registerSimpleBlock("waterworks_steel", p -> p.mapColor(MapColor.COLOR_CYAN).strength(-1.0F, 3600000.0F).sound(SoundType.METAL)));
        return java.util.List.copyOf(all);
    }

    /** The Labyrinth's portal switch: SR2's ball on its foot. Pressed, it sinks into the ground and its lids shut (docs/art_spec_v7/labyrinth/build_rising_switch.py). */
    public static final DeferredBlock<com.pryuan.mcslime.block.PortalSwitchBlock> LABYRINTH_PORTAL_SWITCH =
            BLOCKS.registerBlock("labyrinth_portal_switch", p -> new com.pryuan.mcslime.block.PortalSwitchBlock(p.noLootTable(), true));

    // --- Waterworks sea plants 2026-12-23: SR2's broad and bubble seaweeds and finger corals at 50% (docs/art_spec_v7/labyrinth/build_waterworks_plants.py)
    /** Seaweeds stand a little off the middle of their block, as grass does. */
    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> seaweed(String name, MapColor colour, double width, double height) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthCoralBlock(p.mapColor(colour).noCollision().instabreak().sound(SoundType.WET_GRASS)
                .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ).pushReaction(net.minecraft.world.level.material.PushReaction.POPPED), Block.column(width, 0, height)));
    }

    private static DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> fingerCoral(String name, MapColor colour, double width) {
        return BLOCKS.registerBlock(name, p -> new com.pryuan.mcslime.block.LabyrinthCoralBlock(p.mapColor(colour).noCollision().instabreak().sound(SoundType.WET_GRASS).lightLevel(s -> 5)
                .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED), Block.column(width, 0, 16)));
    }

    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_BROAD_SEAWEED = seaweed("labyrinth_broad_seaweed", MapColor.COLOR_GREEN, 14, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_BUBBLE_SEAWEED = seaweed("labyrinth_bubble_seaweed", MapColor.COLOR_CYAN, 14, 16);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_TALL_BUBBLE_SEAWEED = seaweed("labyrinth_tall_bubble_seaweed", MapColor.COLOR_CYAN, 12, 16);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_BLUE_FINGER_CORAL = fingerCoral("labyrinth_blue_finger_coral", MapColor.COLOR_LIGHT_BLUE, 14);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_PINK_FINGER_CORAL = fingerCoral("labyrinth_pink_finger_coral", MapColor.COLOR_PINK, 10);
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCoralBlock> LABYRINTH_YELLOW_FINGER_CORAL = fingerCoral("labyrinth_yellow_finger_coral", MapColor.COLOR_YELLOW, 14);

    /** SR2's low lamp that throws up Gigi's picture when somebody comes near (textures/models session, 2026-12-27; docs/art_spec_v7/facilities/build_gigi_projector.py). */
    public static final DeferredBlock<com.pryuan.mcslime.block.GigiProjectorBlock> GIGI_PROJECTOR = BLOCKS.registerBlock("gigi_projector",
            p -> new com.pryuan.mcslime.block.GigiProjectorBlock(p.mapColor(MapColor.COLOR_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.METAL)
                    .noOcclusion().noLootTable().lightLevel(s -> s.getValue(com.pryuan.mcslime.block.GigiProjectorBlock.LIT) ? com.pryuan.mcslime.block.GigiProjectorBlock.LIGHT : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)));

    // --- the Prisma Core itself (textures/models session, 2026-12-27; scripts/sr2/prisma_core_body.py, client/render/PrismaCoreRenderer)
    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties coreBody(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_MAGENTA).strength(-1.0F, 3600000.0F).sound(SoundType.SLIME_BLOCK).noLootTable().noOcclusion().noTerrainParticles()
                .forceSolidOn()   // no bucket of water washes it away, however low the skin is in a cell
                .isValidSpawn((s, l, q, t) -> false).isRedstoneConductor((s, l, q) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q, b) -> false)
                .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE);
    }

    /** Its heart: draws the body, and changes it once the labyrinth is purified. */
    public static final DeferredBlock<com.pryuan.mcslime.block.PrismaCoreBlock> PRISMA_CORE = BLOCKS.registerBlock("prisma_core",
            p -> new com.pryuan.mcslime.block.PrismaCoreBlock(coreBody(p)));

    /** What one bumps into. */
    public static final DeferredBlock<com.pryuan.mcslime.block.PrismaCoreSkinBlock> PRISMA_CORE_SKIN = BLOCKS.registerBlock("prisma_core_skin",
            p -> new com.pryuan.mcslime.block.PrismaCoreSkinBlock(coreBody(p).lightLevel(s -> s.getValue(com.pryuan.mcslime.block.PrismaCoreSkinBlock.LEVEL))));

    private McSlimeBlocks() {}

    /** SR2's curled plants of the Terrarium (labyTerrariumTree), one piece a cell; no item, the structures alone use it. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthCurlPlantBlock> LABYRINTH_CURL_PLANT = BLOCKS.registerBlock("labyrinth_curl_plant",
            p -> new com.pryuan.mcslime.block.LabyrinthCurlPlantBlock(p.mapColor(MapColor.PLANT).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.BIG_DRIPLEAF).noOcclusion().noLootTable()));

    /** SR2's jars of the labyrinth, with the sound of its crates. */
    public static final DeferredBlock<com.pryuan.mcslime.block.LabyrinthJarBlock> LABYRINTH_JAR = BLOCKS.registerBlock("labyrinth_jar",
            p -> new com.pryuan.mcslime.block.LabyrinthJarBlock(p.mapColor(MapColor.CLAY).instabreak().randomTicks().noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)
                    .sound(new net.neoforged.neoforge.common.util.DeferredSoundType(1.0F, 1.0F, McSlimeSounds.CRATE_BREAK, () -> net.minecraft.sounds.SoundEvents.DECORATED_POT_STEP,
                            () -> net.minecraft.sounds.SoundEvents.DECORATED_POT_PLACE, () -> net.minecraft.sounds.SoundEvents.DECORATED_POT_HIT, () -> net.minecraft.sounds.SoundEvents.DECORATED_POT_FALL))));
}
