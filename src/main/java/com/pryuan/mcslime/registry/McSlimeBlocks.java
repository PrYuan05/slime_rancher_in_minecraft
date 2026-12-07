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
    public static final DeferredBlock<Block> STARLIGHT_PINK_LEAVES = BLOCKS.registerSimpleBlock("starlight_pink_leaves",
            p -> p.mapColor(MapColor.COLOR_PINK).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion());
    public static final DeferredBlock<Block> STARLIGHT_BLUE_LEAVES = BLOCKS.registerSimpleBlock("starlight_blue_leaves",
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion());
    public static final DeferredBlock<Block> EMBER_GRASS = BLOCKS.registerSimpleBlock("ember_grass",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> EMBER_CYPRESS_LEAVES = BLOCKS.registerSimpleBlock("ember_cypress_leaves",
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.2F).sound(SoundType.GRASS).noOcclusion());
    public static final DeferredBlock<Block> FROZEN_STONE = BLOCKS.registerSimpleBlock("frozen_stone",
            p -> p.mapColor(MapColor.ICE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> ICY_GLACIER_STONE = BLOCKS.registerSimpleBlock("icy_glacier_stone",
            p -> p.mapColor(MapColor.ICE).strength(1.2F, 4.0F).sound(SoundType.GLASS).friction(0.88F));
    public static final DeferredBlock<Block> FROZEN_STONE_BRICKS = BLOCKS.registerSimpleBlock("frozen_stone_bricks",
            p -> p.mapColor(MapColor.ICE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());

    private McSlimeBlocks() {}
}
